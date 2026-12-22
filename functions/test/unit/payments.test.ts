import assert from "node:assert/strict";
import { describe, it } from "node:test";
import { Timestamp } from "firebase-admin/firestore";
import { createGateway } from "../../src/config";
import type { OrderDoc } from "../../src/domain/documents";
import { isNewForStore, newOrderMessage } from "../../src/notifications/newOrder";
import { isDelayed } from "../../src/orders/delayedOrders";
import { InvalidWebhookError, splitOrder, UnauthorizedWebhookError } from "../../src/payments/gateway";
import { MOCK_TOKEN_HEADER, MockPaymentGateway } from "../../src/payments/mockGateway";
import { applyPaymentEvent, type OrderPatch } from "../../src/payments/paymentEvents";
import { needsRefund } from "../../src/payments/refunds";

const at = (minutes: number) => Timestamp.fromMillis(minutes * 60_000);
const order = (changes: Partial<OrderDoc> = {}): OrderDoc => ({
  customerId: "ana", customerName: "Ana", storeId: "s", storeName: "Loja", items: [],
  deliveryType: "ENTREGA", deliveryAddress: "Rua A", paymentMethod: "PIX",
  subtotal: 2000, deliveryFee: 500, total: 2500, commissionAmount: 200,
  status: "AGUARDANDO_PAGAMENTO",
  payment: { provider: "mock", status: "PENDING", chargeId: "c1", pixCopyPaste: "pix" },
  createdAt: at(0), estimatedDeliveryAt: at(40),
  ...changes,
});
const paid = { type: "PAID", chargeId: "c1", amountCents: 2500 } as const;
const failed = { ...paid, type: "FAILED" } as const;
const refunded = { ...paid, type: "REFUNDED" } as const;
const after = (current: OrderDoc, patch: OrderPatch | null): OrderDoc => ({ ...current, ...patch });

describe("aviso de pagamento", () => {
  it("libera o pedido para a loja e recomeça o prazo de entrega", () => {
    const patch = applyPaymentEvent(order(), paid, at(10));
    assert.equal(patch?.status, "PAGO_AGUARDANDO_LOJA");
    assert.equal(patch.payment.status, "PAID");
    assert.equal(patch.estimatedDeliveryAt?.toMillis(), at(50).toMillis());
  });

  it("repetido não muda nada, mesmo com o pedido já em preparo", () => {
    const once = after(order(), applyPaymentEvent(order(), paid, at(1)));
    assert.equal(applyPaymentEvent(once, paid, at(2)), null);
    assert.equal(applyPaymentEvent({ ...once, status: "EM_PREPARO" }, paid, at(2)), null);
    assert.equal(applyPaymentEvent(once, failed, at(2)), null, "recusa atrasada não cancela pedido pago");
  });

  it("com valor ou cobrança diferente é ignorado", () => {
    assert.equal(applyPaymentEvent(order(), { ...paid, amountCents: 1 }, at(1)), null);
    assert.equal(applyPaymentEvent(order(), { ...paid, chargeId: "outra" }, at(1)), null);
  });

  it("recusado cancela o pedido sem gerar estorno", () => {
    const cancelled = after(order(), applyPaymentEvent(order(), failed, at(1)));
    assert.equal(cancelled.status, "CANCELADO");
    assert.equal(needsRefund(cancelled), false);
  });

  it("que chega depois do cancelamento gera estorno, uma vez só", () => {
    const cancelled = order({ status: "CANCELADO" });
    const late = after(cancelled, applyPaymentEvent(cancelled, paid, at(1)));
    assert.equal(late.status, "CANCELADO");
    assert.equal(needsRefund(late), true);

    const done = after(late, applyPaymentEvent(late, refunded, at(2)));
    assert.equal(needsRefund(done), false);
    assert.equal(applyPaymentEvent(done, refunded, at(3)), null);
    assert.equal(applyPaymentEvent(done, paid, at(3)), null, "pagamento antigo não reabre o estorno");
  });
});

describe("estorno", () => {
  it("só acontece em pedido pago e cancelado", () => {
    const payment = { ...order().payment!, status: "PAID" as const };
    assert.equal(needsRefund(order({ status: "CANCELADO", payment })), true);
    assert.equal(needsRefund(order({ status: "ESTORNO_PENDENTE_LOJA", payment })), false);
    assert.equal(needsRefund(order({ status: "CONCLUIDO", payment })), false);
    assert.equal(needsRefund(order({ status: "CANCELADO", payment: { ...payment, status: "REFUND_PENDING" } })), false);
    assert.equal(needsRefund(undefined), false);
  });
});

describe("provedor de pagamento de teste", () => {
  const gateway = new MockPaymentGateway();
  const body = { eventId: "e1", orderId: "p1", ...paid };
  const webhook = (content: unknown, token?: string) => ({
    headers: { [MOCK_TOKEN_HEADER]: token },
    rawBody: Buffer.from(typeof content === "string" ? content : JSON.stringify(content)),
  });

  it("aceita só avisos com o token certo", () => {
    assert.deepEqual(gateway.parseWebhook(webhook(body, "segredo"), "segredo"), body);
    for (const token of [undefined, "", "errado", "segredo2"]) {
      assert.throws(() => gateway.parseWebhook(webhook(body, token), "segredo"), UnauthorizedWebhookError);
    }
    assert.throws(() => gateway.parseWebhook(webhook(body, ""), ""), UnauthorizedWebhookError);
  });

  it("recusa avisos malformados", () => {
    for (const content of ["{", "null", { ...body, orderId: "a/b" }, { ...body, type: "OUTRO" }, { ...body, amountCents: "1" }]) {
      assert.throws(() => gateway.parseWebhook(webhook(content, "s"), "s"), InvalidWebhookError);
    }
  });

  it("a divisão entre loja e GuaraFood sempre soma o total", () => {
    assert.deepEqual(splitOrder(2500, 140), { storeCents: 2360, platformCents: 140 });
    assert.deepEqual(splitOrder(2500, 0), { storeCents: 2500, platformCents: 0 });
    assert.deepEqual(splitOrder(50, 100), { storeCents: 0, platformCents: 50 });
  });

  it("provedor desconhecido nunca vira pagamento de teste", () => {
    assert.throws(() => createGateway("asaas"));
    assert.throws(() => createGateway(""));
  });
});

describe("atraso", () => {
  it("conta só depois do prazo mais 15 minutos, com o pedido na loja ou a caminho", () => {
    for (const status of ["EM_PREPARO", "DESPACHADO"] as const) {
      assert.equal(isDelayed(order({ status }), at(55)), false);
      assert.equal(isDelayed(order({ status }), Timestamp.fromMillis(at(55).toMillis() + 1)), true);
    }
    for (const status of ["PAGO_AGUARDANDO_LOJA", "ATRASADO", "CONCLUIDO", "CANCELADO"] as const) {
      assert.equal(isDelayed(order({ status }), at(999)), false);
    }
  });
});

describe("alerta de novo pedido", () => {
  it("sai uma vez, quando o pagamento é confirmado", () => {
    assert.equal(isNewForStore({ status: "AGUARDANDO_PAGAMENTO" }, { status: "PAGO_AGUARDANDO_LOJA" }), true);
    assert.equal(isNewForStore({ status: "PAGO_AGUARDANDO_LOJA" }, { status: "PAGO_AGUARDANDO_LOJA" }), false);
    assert.equal(isNewForStore({ status: "PAGO_AGUARDANDO_LOJA" }, { status: "EM_PREPARO" }), false);
  });

  it("chega com prioridade alta e sem dados pessoais do cliente", () => {
    const message = newOrderMessage("abc12345", order(), "leo", ["f1"]);
    assert.deepEqual(message.fids, ["f1"]);
    assert.equal(message.android?.priority, "high");
    assert.deepEqual(message.data, {
      type: "NEW_ORDER", orderId: "abc12345", ownerId: "leo", title: "Novo Pedido!", body: "#12345 • R$ 25,00 • Entrega",
    });
  });
});
