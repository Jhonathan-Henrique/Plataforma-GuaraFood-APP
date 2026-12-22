import assert from "node:assert/strict";
import { describe, it } from "node:test";
import { HttpsError } from "firebase-functions/https";
import { commissionCents, isCommissionFree } from "../../src/domain/commission";
import type { MenuItemDoc, StoreDoc } from "../../src/domain/documents";
import { parseOrderRequest } from "../../src/domain/orderRequest";
import { canChangeStatus, ORDER_STATUSES, refundStep, type OrderActor } from "../../src/domain/orderStatus";
import { priceOrder } from "../../src/domain/pricing";

const DAY = 24 * 60 * 60 * 1000;

describe("comissão", () => {
  it("cobra 10% com mínimo de R$ 1,00 e sem teto", () => {
    const cases = [[900, 100], [1004, 100], [1005, 101], [1990, 199], [4000, 400], [20000, 2000], [100000, 10000]];
    for (const [subtotal, expected] of cases) assert.equal(commissionCents(subtotal!, false), expected, `${subtotal}`);
  });

  it("não cobra nada durante a isenção", () => {
    assert.equal(commissionCents(900, true), 0);
    assert.equal(commissionCents(20000, true), 0);
  });

  it("isenta exatamente os 30 primeiros dias da loja", () => {
    const store = { createdAtMillis: 1_000 };
    assert.equal(isCommissionFree(store, 1_000), true);
    assert.equal(isCommissionFree(store, 1_000 + 30 * DAY - 1), true);
    assert.equal(isCommissionFree(store, 1_000 + 30 * DAY), false);
  });

  it("promoFreeUntil prolonga a isenção, mas nunca encurta os 30 dias", () => {
    assert.equal(isCommissionFree({ createdAtMillis: 0, promoFreeUntilMillis: 60 * DAY }, 59 * DAY), true);
    assert.equal(isCommissionFree({ createdAtMillis: 0, promoFreeUntilMillis: 60 * DAY }, 60 * DAY), false);
    assert.equal(isCommissionFree({ createdAtMillis: 0, promoFreeUntilMillis: 5 * DAY }, 20 * DAY), true);
  });

  it("cobra a loja sem data de criação", () => assert.equal(isCommissionFree({}, 1), false));
});

describe("soma do pedido no servidor", () => {
  const store: StoreDoc = { ownerId: "leo", name: "Loja", isOpen: true, deliveryFee: 500, deliveryMaxMinutes: 40 };
  const menu = new Map<string, MenuItemDoc>([
    ["burger", { name: "X-Guará", price: 1990, promoPrice: 1790, options: [{ id: "queijo", name: "Queijo", price: 300, maxQuantity: 3 }] }],
    ["refri", { name: "Refri", price: 600, promoPrice: null }],
    ["pausado", { name: "Pausado", price: 100, isAvailable: false }],
  ]);
  const base = { storeId: "s", deliveryType: "ENTREGA", address: "Rua A, 1", paymentMethod: "PIX" };
  const price = (items: unknown[], extra = {}) => priceOrder(parseOrderRequest({ ...base, items, ...extra }), store, menu);

  it("usa promoção, adicionais e quantidades do cardápio", () => {
    const order = price([
      { id: "burger", quantity: 2, options: [{ id: "queijo", quantity: 2 }], note: " sem cebola " },
      { id: "refri", quantity: 3 },
    ]);
    assert.equal(order.subtotal, (1790 + 600) * 2 + 600 * 3);
    assert.equal(order.deliveryFee, 500);
    assert.equal(order.total, order.subtotal + 500);
    assert.equal(order.items[0]?.note, "sem cebola");
  });

  it("ignora qualquer preço enviado pelo app", () => {
    const order = price([{ id: "burger", quantity: 1, price: 1, unitPrice: 1 }], { subtotal: 1, total: 1, deliveryFee: 0 });
    assert.equal(order.total, 1790 + 500);
  });

  it("não cobra entrega na retirada", () => {
    const order = price([{ id: "refri", quantity: 1 }], { deliveryType: "RETIRADA", address: "" });
    assert.equal(order.total, 600);
  });

  it("recusa item pausado, inexistente ou adicional fora do cardápio", () => {
    const rejected = [
      [{ id: "pausado", quantity: 1 }],
      [{ id: "outro", quantity: 1 }],
      [{ id: "burger", quantity: 1, options: [{ id: "bacon", quantity: 1 }] }],
      [{ id: "burger", quantity: 1, options: [{ id: "queijo", quantity: 4 }] }],
    ];
    for (const items of rejected) assert.throws(() => price(items), hasCode("failed-precondition"));
  });
});

describe("dados recebidos do app", () => {
  const valid = {
    storeId: "s", items: [{ id: "i", quantity: 1 }], deliveryType: "ENTREGA", address: "Rua A", paymentMethod: "CREDIT_CARD",
  };

  it("aceita o pedido válido", () => assert.equal(parseOrderRequest(valid).paymentMethod, "CREDIT_CARD"));

  it("recusa o que estiver fora do formato", () => {
    const twice = { id: "a", quantity: 1 };
    const invalid = [
      null,
      { ...valid, storeId: "s/menuItems" },
      { ...valid, storeId: ".." },
      { ...valid, items: [] },
      { ...valid, items: Array(51).fill(valid.items[0]) },
      ...[0, -1, 1.5, 100, "1", NaN].map((quantity) => ({ ...valid, items: [{ id: "i", quantity }] })),
      { ...valid, items: [{ id: "i", quantity: 1, options: [twice, twice] }] },
      { ...valid, items: [{ id: "i", quantity: 1, note: "x".repeat(141) }] },
      { ...valid, deliveryType: "DRONE" },
      { ...valid, address: "   " },
      { ...valid, paymentMethod: "FIADO" },
    ];
    for (const data of invalid) {
      assert.throws(() => parseOrderRequest(data), hasCode("invalid-argument"), JSON.stringify(data));
    }
  });
});

describe("etapas do pedido", () => {
  const from = (to: (typeof ORDER_STATUSES)[number], actor: OrderActor) =>
    ORDER_STATUSES.filter((status) => canChangeStatus(status, to, actor));

  it("cliente cancela só até a loja aceitar e pede estorno só no atraso", () => {
    assert.deepEqual(from("CANCELADO", "CLIENTE"), ["PAGO_AGUARDANDO_LOJA"]);
    assert.deepEqual(from("ESTORNO_PENDENTE_LOJA", "CLIENTE"), ["ATRASADO"]);
    assert.deepEqual(ORDER_STATUSES.filter((s) => refundStep(s) === "CANCELADO"), ["PAGO_AGUARDANDO_LOJA"]);
    assert.deepEqual(ORDER_STATUSES.filter((s) => refundStep(s) === "ESTORNO_PENDENTE_LOJA"), ["ATRASADO"]);
  });

  it("só a loja decide o estorno e só o sistema confirma pagamento e atraso", () => {
    assert.equal(canChangeStatus("ESTORNO_PENDENTE_LOJA", "CANCELADO", "LOJA"), true);
    assert.equal(canChangeStatus("ESTORNO_PENDENTE_LOJA", "CONCLUIDO", "LOJA"), true);
    for (const actor of ["CLIENTE", "LOJA"] as const) {
      assert.deepEqual(from("PAGO_AGUARDANDO_LOJA", actor), []);
      assert.deepEqual(from("ATRASADO", actor), []);
    }
    assert.deepEqual(from("ATRASADO", "SISTEMA"), ["EM_PREPARO", "DESPACHADO"]);
  });

  it("pedido encerrado não muda mais", () => {
    for (const to of ORDER_STATUSES) {
      for (const actor of ["CLIENTE", "LOJA", "SISTEMA"] as const) {
        assert.equal(canChangeStatus("CONCLUIDO", to, actor) || canChangeStatus("CANCELADO", to, actor), false);
      }
    }
  });
});

function hasCode(code: string) {
  return (error: unknown) => error instanceof HttpsError && error.code === code;
}
