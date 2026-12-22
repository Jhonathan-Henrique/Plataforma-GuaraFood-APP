import { FieldValue, type Firestore } from "firebase-admin/firestore";
import { Collections, type OrderDoc } from "../domain/documents";
import type { PaymentGatewayService } from "./gateway";

export function needsRefund(order: Pick<OrderDoc, "status" | "payment"> | undefined): boolean {
  return order?.status === "CANCELADO" && order.payment?.status === "PAID";
}

/**
 * Devolve o dinheiro de um pedido cancelado. Pode ser repetida à vontade: relê o pedido e usa sempre a mesma chave de
 * idempotência no provedor. Se o provedor falhar, a exceção faz o gatilho tentar de novo.
 */
export async function refundOrder(db: Firestore, gateway: PaymentGatewayService, orderId: string): Promise<boolean> {
  const ref = db.collection(Collections.orders).doc(orderId);
  const order = (await ref.get()).data() as OrderDoc | undefined;
  const chargeId = order?.payment?.chargeId;
  if (!order || !needsRefund(order) || !chargeId) return false;

  const refund = await gateway.refund({
    orderId,
    chargeId,
    idempotencyKey: `refund-${orderId}`,
    amountCents: order.total,
  });
  return db.runTransaction(async (transaction) => {
    const current = (await transaction.get(ref)).data() as OrderDoc;
    if (!needsRefund(current)) return false; // o webhook ou outra execução já registrou o estorno
    transaction.update(ref, {
      "payment.status": refund.status,
      "payment.refundId": refund.refundId,
      updatedAt: FieldValue.serverTimestamp(),
    });
    return true;
  });
}
