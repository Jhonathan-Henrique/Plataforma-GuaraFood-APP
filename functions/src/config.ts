import { defineSecret, defineString } from "firebase-functions/params";
import type { PaymentGatewayService } from "./payments/gateway";
import { MockPaymentGateway } from "./payments/mockGateway";

/** A mesma região do Firestore, exigência dos gatilhos de documento. O app usa este nome em AppContainer.kt. */
export const REGION = "southamerica-east1";

/** Valor em functions/.env. */
const paymentGateway = defineString("PAYMENT_GATEWAY");

/** Token que o provedor envia em cada aviso. Fica no Secret Manager; no emulador, em functions/.secret.local. */
export const paymentWebhookToken = defineSecret("PAYMENT_WEBHOOK_TOKEN");

export function createGateway(name = paymentGateway.value()): PaymentGatewayService {
  switch (name) {
    case "mock":
      return new MockPaymentGateway();
    case "mock-pending":
      return new MockPaymentGateway({ autoApprove: false });
    default:
      // Nunca cair no pagamento de teste por engano: ele aprova tudo sem cobrar.
      throw new Error(`PAYMENT_GATEWAY desconhecido: "${name}"`);
  }
}
