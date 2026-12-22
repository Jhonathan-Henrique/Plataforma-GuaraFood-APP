import { createHash } from "node:crypto";
import { FieldValue, Timestamp, type DocumentReference, type Firestore } from "firebase-admin/firestore";
import { logger } from "firebase-functions";
import { HttpsError } from "firebase-functions/https";
import { commissionCents, isCommissionFree } from "../domain/commission";
import { Collections, shortCode, type MenuItemDoc, type OrderDoc, type StoreDoc } from "../domain/documents";
import { parseOrderRequest, type OrderRequest } from "../domain/orderRequest";
import type { OrderStatus } from "../domain/orderStatus";
import { priceOrder } from "../domain/pricing";
import { splitOrder, type Charge, type PaymentGatewayService } from "../payments/gateway";
import { applyPaymentEvent } from "../payments/paymentEvents";

export interface Customer {
  id: string;
  email: string | null;
}

export interface CreatedOrder {
  orderId: string;
  status: OrderStatus;
  total: number;
}

/**
 * Cria o pedido e inicia o pagamento. O pedido é gravado antes da cobrança: se algo cair no meio do caminho, nunca
 * existe dinheiro recebido sem um pedido correspondente.
 */
export async function placeOrder(
  db: Firestore,
  gateway: PaymentGatewayService,
  customer: Customer,
  data: unknown,
  now = Timestamp.now(),
): Promise<CreatedOrder> {
  const request = parseOrderRequest(data);
  const orders = db.collection(Collections.orders);
  const ref = request.requestId ? orders.doc(orderIdFor(customer.id, request.requestId)) : orders.doc();

  const { order, pixKey } = await saveOrder(db, gateway.provider, ref, customer.id, request, now);
  if (order.status === "CANCELADO") {
    throw new HttpsError("failed-precondition", "Este pedido foi cancelado. Finalize de novo para fazer outro.");
  }
  const isWaitingForCharge = order.status === "AGUARDANDO_PAGAMENTO" && order.payment?.chargeId === null;
  const status = isWaitingForCharge ? await charge(db, gateway, ref, order, customer, pixKey, now) : order.status;
  return { orderId: ref.id, status, total: order.total };
}

/** Se a mesma tentativa já criou o pedido, devolve o que está gravado. */
async function saveOrder(
  db: Firestore,
  provider: string,
  ref: DocumentReference,
  customerId: string,
  request: OrderRequest,
  now: Timestamp,
): Promise<{ order: OrderDoc; pixKey: string }> {
  const storeRef = db.collection(Collections.stores).doc(request.storeId);
  const menuRefs = [...new Set(request.items.map((item) => item.id))].map((id) =>
    storeRef.collection(Collections.menuItems).doc(id),
  );

  return db.runTransaction(async (transaction) => {
    const [saved, storeDoc, userDoc, payoutDoc, ...menuDocs] = await transaction.getAll(
      ref,
      storeRef,
      db.collection(Collections.users).doc(customerId),
      storeRef.collection("private").doc("payout"),
      ...menuRefs,
    );
    const pixKey = (payoutDoc?.get("pixKey") as string | undefined) ?? "";
    if (saved?.exists) return { order: saved.data() as OrderDoc, pixKey };

    const store = storeDoc?.data() as StoreDoc | undefined;
    if (!store?.isOpen) throw new HttpsError("failed-precondition", "A loja está fechada no momento.");

    const menu = new Map(menuDocs.filter((doc) => doc.exists).map((doc) => [doc.id, doc.data() as MenuItemDoc]));
    const priced = priceOrder(request, store, menu);
    const isFree = isCommissionFree(
      { createdAtMillis: store.createdAt?.toMillis(), promoFreeUntilMillis: store.promoFreeUntil?.toMillis() },
      now.toMillis(),
    );
    const order: OrderDoc = {
      customerId,
      customerName: (userDoc?.get("name") as string | undefined) ?? "Cliente",
      storeId: request.storeId,
      storeName: store.name,
      ...priced,
      deliveryType: request.deliveryType,
      deliveryAddress: request.address,
      paymentMethod: request.paymentMethod,
      commissionAmount: commissionCents(priced.subtotal, isFree),
      status: "AGUARDANDO_PAGAMENTO",
      payment: { provider, status: "PENDING", chargeId: null, pixCopyPaste: null },
      createdAt: now,
      estimatedDeliveryAt: Timestamp.fromMillis(now.toMillis() + store.deliveryMaxMinutes * 60_000),
    };
    transaction.create(ref, order);
    return { order, pixKey };
  });
}

async function charge(
  db: Firestore,
  gateway: PaymentGatewayService,
  ref: DocumentReference,
  order: OrderDoc,
  customer: Customer,
  pixKey: string,
  now: Timestamp,
): Promise<OrderStatus> {
  let result: Charge | null = null;
  try {
    result = await gateway.createCharge({
      orderId: ref.id,
      idempotencyKey: ref.id,
      method: order.paymentMethod,
      amountCents: order.total,
      description: `GuaraFood #${shortCode(ref.id)} - ${order.storeName}`,
      customer: { id: customer.id, name: order.customerName, email: customer.email },
      split: { storeId: order.storeId, pixKey, ...splitOrder(order.total, order.commissionAmount) },
    });
  } catch (error) {
    logger.error("Falha ao criar a cobrança", error, { orderId: ref.id });
  }

  const status = await db.runTransaction<OrderStatus>(async (transaction) => {
    const current = (await transaction.get(ref)).data() as OrderDoc;
    const payment = current.payment;
    const updatedAt = FieldValue.serverTimestamp();
    if (!payment || payment.status !== "PENDING") return current.status; // o webhook chegou antes

    if (result?.status === "PENDING") {
      const { chargeId, pixCopyPaste = null } = result;
      transaction.update(ref, { payment: { ...payment, chargeId, pixCopyPaste }, updatedAt });
      return current.status;
    }
    if (!result) {
      // Sem resposta do provedor. Se a cobrança existir mesmo assim, o webhook a encontra cancelada e ela é estornada.
      transaction.update(ref, { status: "CANCELADO", payment: { ...payment, status: "FAILED" }, updatedAt });
      return "CANCELADO";
    }
    const event = { type: result.status, chargeId: result.chargeId, amountCents: order.total };
    const patch = applyPaymentEvent(current, event, now);
    if (patch) transaction.update(ref, { ...patch, updatedAt });
    return patch?.status ?? current.status;
  });
  if (status === "CANCELADO") {
    throw new HttpsError("aborted", "O pagamento não foi aceito. Tente de novo.");
  }
  return status;
}

/** O mesmo cliente repetindo a mesma tentativa chega sempre ao mesmo pedido, e não ao de outra pessoa. */
function orderIdFor(customerId: string, requestId: string): string {
  return createHash("sha256").update(`${customerId}/${requestId}`).digest("hex").slice(0, 24);
}
