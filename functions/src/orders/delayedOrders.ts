import { FieldValue, Timestamp, type Firestore } from "firebase-admin/firestore";
import { Collections, type OrderDoc } from "../domain/documents";
import { canChangeStatus, ORDER_STATUSES } from "../domain/orderStatus";

/** Tolerância depois do prazo informado ao cliente. Igual a DELAY_GRACE_MINUTES, em OrderStatus.kt. */
export const GRACE_MINUTES = 15;

/** Acima disso, o restante fica para a próxima execução, alguns minutos depois. */
const MAX_PER_RUN = 500;

export function isDelayed(order: Pick<OrderDoc, "status" | "estimatedDeliveryAt">, now: Timestamp): boolean {
  return (
    canChangeStatus(order.status, "ATRASADO", "SISTEMA") &&
    now.toMillis() > order.estimatedDeliveryAt.toMillis() + GRACE_MINUTES * 60_000
  );
}

/** Marca como ATRASADO o que passou do prazo e da tolerância. Devolve quantos pedidos mudaram. */
export async function markDelayedOrders(db: Firestore, now = Timestamp.now()): Promise<number> {
  const candidates = await db
    .collection(Collections.orders)
    .where("status", "in", ORDER_STATUSES.filter((status) => canChangeStatus(status, "ATRASADO", "SISTEMA")))
    .where("estimatedDeliveryAt", "<", Timestamp.fromMillis(now.toMillis() - GRACE_MINUTES * 60_000))
    .orderBy("estimatedDeliveryAt")
    .limit(MAX_PER_RUN)
    .get();

  // Cada pedido é relido na transação: a loja pode ter concluído ou cancelado enquanto a lista era percorrida.
  const changes = await Promise.all(
    candidates.docs.map(({ ref }) =>
      db.runTransaction(async (transaction) => {
        const order = (await transaction.get(ref)).data() as OrderDoc | undefined;
        if (!order || !isDelayed(order, now)) return false;
        transaction.update(ref, { status: "ATRASADO", updatedAt: FieldValue.serverTimestamp() });
        return true;
      }),
    ),
  );
  return changes.filter(Boolean).length;
}
