import { initializeApp } from "firebase-admin/app";
import { getFirestore } from "firebase-admin/firestore";
import { getMessaging } from "firebase-admin/messaging";
import { logger, setGlobalOptions } from "firebase-functions";
import { onDocumentUpdated } from "firebase-functions/firestore";
import { HttpsError, onCall, onRequest, type CallableRequest } from "firebase-functions/https";
import { onSchedule } from "firebase-functions/scheduler";
import { createGateway, paymentWebhookToken, REGION } from "./config";
import type { OrderDoc } from "./domain/documents";
import { isNewForStore, notifyStore } from "./notifications/newOrder";
import * as statusChanges from "./orders/changeStatus";
import { placeOrder } from "./orders/createOrder";
import { markDelayedOrders } from "./orders/delayedOrders";
import { InvalidWebhookError, UnauthorizedWebhookError } from "./payments/gateway";
import { processPaymentEvent } from "./payments/paymentEvents";
import { needsRefund, refundOrder } from "./payments/refunds";

initializeApp();
// O limite de instâncias protege a conta de uma enxurrada de chamadas.
setGlobalOptions({ region: REGION, maxInstances: 10 });

/** App do cliente: cria o pedido com preços, taxa e comissão calculados aqui. */
export const createOrder = onCall((request) => {
  const { uid, token } = signedIn(request);
  return placeOrder(getFirestore(), createGateway(), { id: uid, email: token.email ?? null }, request.data);
});

/** App do cliente e da loja: aceitar, despachar, concluir, cancelar, aprovar ou contestar o estorno. */
export const changeOrderStatus = onCall(async (request) => ({
  status: await statusChanges.changeOrderStatus(getFirestore(), signedIn(request).uid, request.data),
}));

/** App do cliente: cancela antes do aceite ou, no atraso, abre a análise da loja. */
export const requestOrderRefund = onCall(async (request) => ({
  status: await statusChanges.requestOrderRefund(getFirestore(), signedIn(request).uid, request.data),
}));

/** Provedor de pagamento: confirmação, recusa e estorno. Responder 200 encerra as novas tentativas dele. */
export const handlePaymentWebhook = onRequest({ secrets: [paymentWebhookToken] }, async (request, response) => {
  if (request.method !== "POST") {
    response.status(405).send("Use POST");
    return;
  }
  const gateway = createGateway();
  try {
    const event = gateway.parseWebhook(request, paymentWebhookToken.value());
    const result = event ? await processPaymentEvent(getFirestore(), gateway.provider, event) : "ignored";
    response.status(200).json({ result });
  } catch (error) {
    if (error instanceof UnauthorizedWebhookError) {
      response.status(401).send("Não autorizado");
    } else if (error instanceof InvalidWebhookError) {
      response.status(400).send(error.message);
    } else {
      logger.error("Falha ao processar o aviso de pagamento", error);
      response.status(500).send("Tente de novo");
    }
  }
});

/** Todo pedido pago que é cancelado, por qualquer caminho, tem o dinheiro devolvido. Repete se o provedor falhar. */
export const refundCancelledOrder = onDocumentUpdated({ document: "orders/{orderId}", retry: true }, async (event) => {
  if (!needsRefund(event.data?.after.data() as OrderDoc | undefined)) return;
  await refundOrder(getFirestore(), createGateway(), event.params.orderId);
});

/** Alerta "Novo Pedido!" nos aparelhos da loja. Todo pedido nasce aguardando pagamento, então basta ouvir mudanças. */
export const notifyNewOrder = onDocumentUpdated("orders/{orderId}", async (event) => {
  const after = event.data?.after.data() as OrderDoc | undefined;
  if (!after || !isNewForStore(event.data?.before.data(), after)) return;
  await notifyStore(getFirestore(), getMessaging(), event.params.orderId, after);
});

/** Marca os atrasos sem depender de nenhum app aberto. */
export const checkDelayedOrders = onSchedule("every 5 minutes", async () => {
  const count = await markDelayedOrders(getFirestore());
  if (count > 0) logger.info(`${count} pedido(s) marcado(s) como atrasado(s)`);
});

function signedIn(request: CallableRequest): NonNullable<CallableRequest["auth"]> {
  if (!request.auth) throw new HttpsError("unauthenticated", "Entre na sua conta para continuar.");
  return request.auth;
}
