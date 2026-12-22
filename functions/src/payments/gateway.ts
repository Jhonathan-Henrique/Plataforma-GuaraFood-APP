import type { PaymentMethod } from "../domain/documents";

/**
 * Contrato com o provedor de pagamento (Asaas, Pagar.me, Mercado Pago...). Para ligar um provedor real:
 * 1. implemente esta interface em um arquivo desta pasta;
 * 2. inclua-o em createGateway() de config.ts e mude PAYMENT_GATEWAY em functions/.env;
 * 3. guarde a chave da API com defineSecret(), nunca no código nem no .env.
 */
export interface PaymentGatewayService {
  readonly provider: string;

  /** Cobra o cliente já dividindo o valor na origem. Repetir a idempotencyKey não pode gerar outra cobrança. */
  createCharge(request: ChargeRequest): Promise<Charge>;

  /** Devolve o valor ao cliente e desfaz a divisão. Repetir a idempotencyKey não pode estornar duas vezes. */
  refund(request: RefundRequest): Promise<Refund>;

  /**
   * Confere a autenticidade do aviso e o traduz. Devolve nulo para avisos que não interessam ao pedido.
   * Lança UnauthorizedWebhookError se a assinatura ou o token não conferir.
   */
  parseWebhook(request: WebhookRequest, secret: string): PaymentEvent | null;
}

export interface Split {
  storeId: string;
  /** Chave informada pela loja. Provedores reais costumam exigir também o id da conta da loja neles. */
  pixKey: string;
  storeCents: number;
  /** Comissão do GuaraFood. */
  platformCents: number;
}

export interface ChargeRequest {
  orderId: string;
  idempotencyKey: string;
  method: PaymentMethod;
  amountCents: number;
  description: string;
  customer: { id: string; name: string; email: string | null };
  split: Split;
}

export interface Charge {
  chargeId: string;
  status: "PENDING" | "PAID" | "FAILED";
  pixCopyPaste?: string;
}

export interface RefundRequest {
  orderId: string;
  chargeId: string;
  idempotencyKey: string;
  amountCents: number;
}

export interface Refund {
  refundId: string;
  /** REFUND_PENDING quando o provedor confirma depois, pelo webhook. */
  status: "REFUNDED" | "REFUND_PENDING";
}

export interface WebhookRequest {
  headers: Record<string, string | string[] | undefined>;
  /** Corpo exato recebido: alguns provedores assinam os bytes, não o JSON. */
  rawBody: Buffer;
}

export interface PaymentEvent {
  /** Único por aviso; o mesmo aviso reenviado traz o mesmo id. */
  eventId: string;
  type: "PAID" | "FAILED" | "REFUNDED";
  orderId: string;
  chargeId: string;
  amountCents: number;
}

export class UnauthorizedWebhookError extends Error {}
export class InvalidWebhookError extends Error {}

/** A loja recebe os itens e a entrega, menos a comissão. As partes sempre somam o total. */
export function splitOrder(total: number, commission: number): Pick<Split, "storeCents" | "platformCents"> {
  const platformCents = Math.min(commission, total);
  return { storeCents: total - platformCents, platformCents };
}
