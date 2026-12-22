import type { Firestore } from "firebase-admin/firestore";
import type { BatchResponse, FidMulticastMessage } from "firebase-admin/messaging";
import { logger } from "firebase-functions";
import { Collections, shortCode, type OrderDoc } from "../domain/documents";

/** A parte do Firebase Messaging usada aqui. */
export interface AlertSender {
  sendEachForMulticast(message: FidMulticastMessage): Promise<BatchResponse>;
}

const MAX_DEVICES = 20;
const TIME_TO_LIVE_MILLIS = 60 * 60 * 1000;

/** O pedido acabou de ficar pago, ou seja, chegou à loja. */
export function isNewForStore(before: Partial<OrderDoc> | undefined, after: Partial<OrderDoc> | undefined): boolean {
  return after?.status === "PAGO_AGUARDANDO_LOJA" && before?.status !== "PAGO_AGUARDANDO_LOJA";
}

/**
 * Só dados, sem "notification": assim o app sempre recebe a mensagem, mesmo fechado, e mostra o alerta apenas se
 * ownerId ainda for a conta aberta no aparelho.
 */
export function newOrderMessage(
  orderId: string,
  order: Pick<OrderDoc, "total" | "deliveryType">,
  ownerId: string,
  installationIds: string[],
): FidMulticastMessage {
  const total = (order.total / 100).toFixed(2).replace(".", ",");
  return {
    fids: installationIds,
    data: {
      type: "NEW_ORDER",
      orderId,
      ownerId,
      title: "Novo Pedido!",
      body: `#${shortCode(orderId)} • R$ ${total} • ${order.deliveryType === "ENTREGA" ? "Entrega" : "Retirada"}`,
    },
    android: { priority: "high", ttl: TIME_TO_LIVE_MILLIS },
  };
}

/** Avisa todos os aparelhos da loja, gravados pelo app com o id da instalação, e esquece os que não existem mais. */
export async function notifyStore(
  db: Firestore,
  messaging: AlertSender,
  orderId: string,
  order: OrderDoc,
): Promise<number> {
  const storeRef = db.collection(Collections.stores).doc(order.storeId);
  const [store, devices] = await Promise.all([
    storeRef.get(),
    storeRef.collection(Collections.devices).orderBy("updatedAt", "desc").limit(MAX_DEVICES).get(),
  ]);
  if (devices.empty) return 0;

  const message = newOrderMessage(
    orderId,
    order,
    store.get("ownerId") as string,
    devices.docs.map((device) => device.id),
  );
  const { responses, successCount } = await messaging.sendEachForMulticast(message);
  await Promise.all(
    responses.map(async ({ error }, index) => {
      if (error?.code.endsWith("-not-registered")) {
        await devices.docs[index]?.ref.delete();
      } else if (error) {
        logger.warn("Falha ao avisar um aparelho da loja", { orderId, code: error.code });
      }
    }),
  );
  return successCount;
}
