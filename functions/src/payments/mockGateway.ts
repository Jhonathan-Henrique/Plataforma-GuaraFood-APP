import { timingSafeEqual } from "node:crypto";
import {
  InvalidWebhookError,
  UnauthorizedWebhookError,
  type Charge,
  type ChargeRequest,
  type PaymentEvent,
  type PaymentGatewayService,
  type Refund,
  type RefundRequest,
  type WebhookRequest,
} from "./gateway";

export const MOCK_TOKEN_HEADER = "x-webhook-token";

/** Pagamento de teste: não movimenta dinheiro. Ids derivados do pedido imitam a idempotência de um provedor real. */
export class MockPaymentGateway implements PaymentGatewayService {
  readonly provider = "mock";

  /** Sem aprovação automática, o pedido espera um aviso no webhook, como acontecerá no Pix de verdade. */
  constructor(private readonly options: { autoApprove: boolean } = { autoApprove: true }) {}

  createCharge(request: ChargeRequest): Promise<Charge> {
    const chargeId = `mock-${request.idempotencyKey}`;
    if (this.options.autoApprove) return Promise.resolve({ chargeId, status: "PAID" });
    return Promise.resolve({
      chargeId,
      status: "PENDING",
      ...(request.method === "PIX" ? { pixCopyPaste: `PIX-DE-TESTE-${request.orderId}` } : {}),
    });
  }

  refund(request: RefundRequest): Promise<Refund> {
    return Promise.resolve({ refundId: `mock-${request.idempotencyKey}`, status: "REFUNDED" });
  }

  parseWebhook(request: WebhookRequest, secret: string): PaymentEvent {
    if (!isSameToken(request.headers[MOCK_TOKEN_HEADER], secret)) throw new UnauthorizedWebhookError();
    return parseEvent(request.rawBody);
  }
}

/** Compara sem revelar, pelo tempo de resposta, quantos caracteres estão certos. Segredo vazio nunca confere. */
function isSameToken(received: string | string[] | undefined, expected: string): boolean {
  if (typeof received !== "string" || expected === "") return false;
  const a = Buffer.from(received);
  const b = Buffer.from(expected);
  return a.length === b.length && timingSafeEqual(a, b);
}

function parseEvent(rawBody: Buffer): PaymentEvent {
  let body: Partial<Record<keyof PaymentEvent, unknown>> | null;
  try {
    body = JSON.parse(rawBody.toString("utf8")) as typeof body;
  } catch {
    throw new InvalidWebhookError("JSON inválido");
  }
  const { eventId, type, orderId, chargeId, amountCents } = body ?? {};
  const isId = (value: unknown): value is string => typeof value === "string" && /^[\w-]{1,128}$/.test(value);
  if (
    !isId(eventId) ||
    !isId(orderId) ||
    !isId(chargeId) ||
    (type !== "PAID" && type !== "FAILED" && type !== "REFUNDED") ||
    typeof amountCents !== "number"
  ) {
    throw new InvalidWebhookError("Campos obrigatórios: eventId, type, orderId, chargeId e amountCents");
  }
  return { eventId, type, orderId, chargeId, amountCents };
}
