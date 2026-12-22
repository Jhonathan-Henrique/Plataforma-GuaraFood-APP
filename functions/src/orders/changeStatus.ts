import { FieldValue, type Firestore } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/https";
import { Collections, type OrderDoc } from "../domain/documents";
import { documentId } from "../domain/orderRequest";
import { canChangeStatus, isOrderStatus, refundStep, type OrderActor, type OrderStatus } from "../domain/orderStatus";

/** Mudança pedida pelo cliente ou pela loja. O papel vem do banco, nunca do app. */
export async function changeOrderStatus(db: Firestore, userId: string, data: unknown): Promise<OrderStatus> {
  const { orderId, status } = (data ?? {}) as { orderId?: unknown; status?: unknown };
  if (!isOrderStatus(status)) throw new HttpsError("invalid-argument", "Etapa do pedido inválida.");
  return moveOrder(db, userId, documentId(orderId, "orderId"), (current, actors) =>
    actors.some((actor) => canChangeStatus(current, status, actor)) ? status : null,
  );
}

/**
 * Cliente pede o dinheiro de volta. Até a loja aceitar, o pedido é cancelado na hora; se atrasou, a loja analisa.
 * O estorno em si é feito por refundCancelledOrder, assim que o pedido fica CANCELADO.
 */
export async function requestOrderRefund(db: Firestore, userId: string, data: unknown): Promise<OrderStatus> {
  const { orderId } = (data ?? {}) as { orderId?: unknown };
  return moveOrder(db, userId, documentId(orderId, "orderId"), (current, actors) =>
    actors.includes("CLIENTE") ? refundStep(current) : null,
  );
}

async function moveOrder(
  db: Firestore,
  userId: string,
  orderId: string,
  nextStatus: (current: OrderStatus, actors: OrderActor[]) => OrderStatus | null,
): Promise<OrderStatus> {
  const ref = db.collection(Collections.orders).doc(orderId);
  return db.runTransaction(async (transaction) => {
    const order = (await transaction.get(ref)).data() as OrderDoc | undefined;
    const store = order && (await transaction.get(db.collection(Collections.stores).doc(order.storeId)));

    // Quem compra na própria loja tem os dois papéis.
    const actors: OrderActor[] = [];
    if (order?.customerId === userId) actors.push("CLIENTE");
    if (store?.get("ownerId") === userId) actors.push("LOJA");
    if (!order || actors.length === 0) throw new HttpsError("permission-denied", "Este pedido não é seu.");

    const next = nextStatus(order.status, actors);
    if (!next) {
      throw new HttpsError("failed-precondition", "Este pedido acabou de mudar. Confira o status atual.");
    }
    transaction.update(ref, { status: next, updatedAt: FieldValue.serverTimestamp() });
    return next;
  });
}
