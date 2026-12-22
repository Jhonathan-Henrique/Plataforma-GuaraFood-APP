import { FieldValue, Timestamp, type Firestore } from "firebase-admin/firestore";
import { logger } from "firebase-functions";
import { Collections, type OrderDoc, type PaymentDoc } from "../domain/documents";
import type { OrderStatus } from "../domain/orderStatus";
import type { PaymentEvent } from "./gateway";

export interface OrderPatch {
  status?: OrderStatus;
  payment: PaymentDoc;
  estimatedDeliveryAt?: Timestamp;
}

/**
 * O que um aviso de pagamento muda no pedido, ou nulo se não muda nada. Reaplicar o mesmo aviso devolve nulo, e avisos
 * fora de ordem não fazem o pedido voltar atrás.
 */
export function applyPaymentEvent(
  order: OrderDoc,
  event: Pick<PaymentEvent, "type" | "chargeId" | "amountCents">,
  now: Timestamp,
): OrderPatch | null {
  const payment = order.payment;
  if (!payment) return null;
  if (payment.chargeId !== null && payment.chargeId !== event.chargeId) return null;
  const isAwaiting = order.status === "AGUARDANDO_PAGAMENTO";

  switch (event.type) {
    case "PAID": {
      if (payment.status !== "PENDING" && payment.status !== "FAILED") return null;
      if (event.amountCents !== order.total) return null;
      const paid: PaymentDoc = { ...payment, status: "PAID", chargeId: event.chargeId, pixCopyPaste: null };
      // Pagamento que chega depois do cancelamento: fica como pago e refundCancelledOrder devolve o valor.
      if (!isAwaiting) return { payment: paid };
      // O prazo de entrega só começa a contar quando a loja recebe o pedido.
      const deliveryMillis = order.estimatedDeliveryAt.toMillis() - order.createdAt.toMillis();
      return {
        status: "PAGO_AGUARDANDO_LOJA",
        payment: paid,
        estimatedDeliveryAt: Timestamp.fromMillis(now.toMillis() + deliveryMillis),
      };
    }
    case "FAILED":
      if (!isAwaiting) return null;
      return {
        status: "CANCELADO",
        payment: { ...payment, status: "FAILED", chargeId: event.chargeId, pixCopyPaste: null },
      };
    case "REFUNDED":
      if (payment.status !== "PAID" && payment.status !== "REFUND_PENDING") return null;
      return { payment: { ...payment, status: "REFUNDED" } };
  }
}

export type EventOutcome = "applied" | "ignored" | "duplicate";

/** Registra o aviso e muda o pedido na mesma transação: um aviso reenviado nunca é aplicado duas vezes. */
export async function processPaymentEvent(
  db: Firestore,
  provider: string,
  event: PaymentEvent,
  now = Timestamp.now(),
): Promise<EventOutcome> {
  const eventRef = db.collection(Collections.paymentEvents).doc(`${provider}:${event.eventId}`);
  const orderRef = db.collection(Collections.orders).doc(event.orderId);

  const outcome = await db.runTransaction<EventOutcome>(async (transaction) => {
    const [savedEvent, savedOrder] = await transaction.getAll(eventRef, orderRef);
    if (savedEvent?.exists) return "duplicate";
    const order = savedOrder?.data() as OrderDoc | undefined;
    const patch = order ? applyPaymentEvent(order, event, now) : null;
    const result = patch ? "applied" : "ignored";
    transaction.create(eventRef, { ...event, provider, outcome: result, receivedAt: now });
    if (patch) transaction.update(orderRef, { ...patch, updatedAt: FieldValue.serverTimestamp() });
    return result;
  });
  if (outcome === "ignored") {
    logger.warn("Aviso de pagamento sem efeito: pedido, cobrança, valor ou etapa não conferem", { provider, ...event });
  }
  return outcome;
}
