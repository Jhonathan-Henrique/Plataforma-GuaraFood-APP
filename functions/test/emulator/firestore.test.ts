// Usa o emulador do Firestore para provar as transações: npm run test:emulator (precisa de Java).
import assert from "node:assert/strict";
import { beforeEach, describe, it } from "node:test";
import { initializeApp } from "firebase-admin/app";
import { getFirestore, Timestamp } from "firebase-admin/firestore";
import type { BatchResponse, FidMulticastMessage } from "firebase-admin/messaging";
import type { OrderDoc } from "../../src/domain/documents";
import { notifyStore } from "../../src/notifications/newOrder";
import { changeOrderStatus, requestOrderRefund } from "../../src/orders/changeStatus";
import { placeOrder } from "../../src/orders/createOrder";
import { markDelayedOrders } from "../../src/orders/delayedOrders";
import type { ChargeRequest, PaymentEvent, RefundRequest } from "../../src/payments/gateway";
import { MockPaymentGateway } from "../../src/payments/mockGateway";
import { processPaymentEvent } from "../../src/payments/paymentEvents";
import { refundOrder } from "../../src/payments/refunds";

assert.ok(process.env.FIRESTORE_EMULATOR_HOST, "Rode com npm run test:emulator: este teste apaga o banco.");
const projectId = "demo-guarafood";
initializeApp({ projectId });
const db = getFirestore();

const DAY = 24 * 60 * 60 * 1000;
const now = Timestamp.fromMillis(1_800_000_000_000);
const daysAgo = (days: number) => Timestamp.fromMillis(now.toMillis() - days * DAY);
const ana = { id: "ana", email: "ana@example.com" };

/** Conta o que chegaria ao provedor real. */
class SpyGateway extends MockPaymentGateway {
  charges: ChargeRequest[] = [];
  refunds: RefundRequest[] = [];
  isDown = false;
  override createCharge(request: ChargeRequest) {
    this.charges.push(request);
    return this.isDown ? Promise.reject(new Error("fora do ar")) : super.createCharge(request);
  }
  override refund(request: RefundRequest) {
    this.refunds.push(request);
    return this.isDown ? Promise.reject(new Error("fora do ar")) : super.refund(request);
  }
}

const request = (extra = {}) => ({
  storeId: "loja", items: [{ id: "burger", quantity: 2 }], deliveryType: "ENTREGA", address: "Rua A, 1", paymentMethod: "PIX",
  ...extra,
});
const read = async (id: string) => (await db.collection("orders").doc(id).get()).data() as OrderDoc;
const setStore = (data: object) => db.doc("stores/loja").set(data, { merge: true });
const code = (expected: string) => (error: { code?: string }) => error.code === expected;

beforeEach(async () => {
  await fetch(
    `http://${process.env.FIRESTORE_EMULATOR_HOST}/emulator/v1/projects/${projectId}/databases/(default)/documents`,
    { method: "DELETE" },
  );
  await setStore({
    ownerId: "leo", name: "Loja", isOpen: true, deliveryFee: 500, deliveryMaxMinutes: 40, createdAt: daysAgo(31),
  });
  await db.doc("stores/loja/private/payout").set({ pixKey: "leo@example.com" });
  await db.doc("stores/loja/menuItems/burger").set({ name: "X-Guará", price: 2000, promoPrice: null, isAvailable: true });
  await db.doc("users/ana").set({ name: "Ana", role: "CUSTOMER" });
});

describe("createOrder", () => {
  it("grava preços e comissão do servidor e divide o pagamento", async () => {
    const gateway = new SpyGateway();
    const result = await placeOrder(db, gateway, ana, request({ subtotal: 1, commissionAmount: 0 }), now);
    const order = await read(result.orderId);
    assert.deepEqual([order.subtotal, order.deliveryFee, order.total, order.commissionAmount], [4000, 500, 4500, 400]);
    assert.equal(order.status, "PAGO_AGUARDANDO_LOJA");
    assert.equal(order.customerName, "Ana");
    assert.equal(result.total, 4500);
    assert.equal(gateway.charges[0]?.amountCents, 4500);
    assert.deepEqual(gateway.charges[0]?.split, {
      storeId: "loja", pixKey: "leo@example.com", storeCents: 4100, platformCents: 400,
    });
  });

  it("não cobra comissão nos 30 primeiros dias nem durante a promoção", async () => {
    await setStore({ createdAt: daysAgo(29) });
    const trial = await placeOrder(db, new SpyGateway(), ana, request(), now);
    assert.equal((await read(trial.orderId)).commissionAmount, 0);

    await setStore({ createdAt: daysAgo(90), promoFreeUntil: daysAgo(-1) });
    const promo = await placeOrder(db, new SpyGateway(), ana, request(), now);
    assert.equal((await read(promo.orderId)).commissionAmount, 0);
  });

  it("reenvio simultâneo da mesma tentativa cria um pedido só", async () => {
    const gateway = new SpyGateway();
    const attempts = await Promise.all([1, 2, 3].map(() => placeOrder(db, gateway, ana, request({ requestId: "t1" }), now)));
    assert.equal(new Set(attempts.map((attempt) => attempt.orderId)).size, 1);
    assert.equal(new Set(gateway.charges.map((charge) => charge.idempotencyKey)).size, 1);
    assert.equal((await db.collection("orders").get()).size, 1);

    const other = await placeOrder(db, gateway, { id: "bia", email: null }, request({ requestId: "t1" }), now);
    assert.notEqual(other.orderId, attempts[0]?.orderId);
  });

  it("recusa loja fechada ou inexistente sem gravar nada", async () => {
    await setStore({ isOpen: false });
    await assert.rejects(placeOrder(db, new SpyGateway(), ana, request(), now), code("failed-precondition"));
    await assert.rejects(placeOrder(db, new SpyGateway(), ana, request({ storeId: "x" }), now), code("failed-precondition"));
    assert.equal((await db.collection("orders").get()).size, 0);
  });

  it("com o provedor fora do ar, cancela o pedido e avisa", async () => {
    const gateway = new SpyGateway();
    gateway.isDown = true;
    await assert.rejects(placeOrder(db, gateway, ana, request(), now), code("aborted"));
    const [saved] = (await db.collection("orders").get()).docs;
    assert.equal(saved?.get("status"), "CANCELADO");
    assert.equal(saved?.get("payment.status"), "FAILED");
  });
});

describe("webhook", () => {
  const place = async () => {
    const { orderId, status } = await placeOrder(db, new MockPaymentGateway({ autoApprove: false }), ana, request(), now);
    assert.equal(status, "AGUARDANDO_PAGAMENTO");
    const event: PaymentEvent = {
      eventId: "e1", type: "PAID", orderId, chargeId: (await read(orderId)).payment!.chargeId!, amountCents: 4500,
    };
    return { orderId, event };
  };

  it("aplica uma vez o aviso recebido várias vezes ao mesmo tempo", async () => {
    const { orderId, event } = await place();
    const outcomes = await Promise.all([1, 2, 3, 4].map(() => processPaymentEvent(db, "mock", event, now)));
    assert.deepEqual(outcomes.sort(), ["applied", "duplicate", "duplicate", "duplicate"]);
    assert.equal((await read(orderId)).status, "PAGO_AGUARDANDO_LOJA");
  });

  it("não aceita valor diferente nem pedido desconhecido", async () => {
    const { orderId, event } = await place();
    assert.equal(await processPaymentEvent(db, "mock", { ...event, amountCents: 1 }, now), "ignored");
    assert.equal(await processPaymentEvent(db, "mock", { ...event, eventId: "e2", orderId: "x" }, now), "ignored");
    assert.equal((await read(orderId)).status, "AGUARDANDO_PAGAMENTO");
  });
});

describe("etapas e estorno", () => {
  it("cliente cancela antes do aceite e o dinheiro volta uma vez só", async () => {
    const gateway = new SpyGateway();
    const { orderId } = await placeOrder(db, gateway, ana, request(), now);
    assert.equal(await requestOrderRefund(db, "ana", { orderId }), "CANCELADO");

    gateway.isDown = true;
    await assert.rejects(refundOrder(db, gateway, orderId));
    assert.equal((await read(orderId)).payment?.status, "PAID", "continua pendente para nova tentativa");

    gateway.isDown = false;
    assert.equal(await refundOrder(db, gateway, orderId), true);
    assert.equal(await refundOrder(db, gateway, orderId), false);
    assert.equal((await read(orderId)).payment?.status, "REFUNDED");
    assert.deepEqual(gateway.refunds.map((refund) => refund.idempotencyKey), [`refund-${orderId}`, `refund-${orderId}`]);
    assert.equal(gateway.refunds.at(-1)?.amountCents, 4500);
  });

  it("no atraso, o cliente pede e a loja decide", async () => {
    const { orderId } = await placeOrder(db, new SpyGateway(), ana, request(), now);
    await changeOrderStatus(db, "leo", { orderId, status: "EM_PREPARO" });
    await assert.rejects(requestOrderRefund(db, "ana", { orderId }), code("failed-precondition"));

    const minutes = (value: number) => Timestamp.fromMillis(now.toMillis() + value * 60_000);
    assert.equal(await markDelayedOrders(db, minutes(54)), 0);
    assert.equal(await markDelayedOrders(db, minutes(56)), 1);
    assert.equal(await markDelayedOrders(db, minutes(57)), 0);

    assert.equal(await requestOrderRefund(db, "ana", { orderId }), "ESTORNO_PENDENTE_LOJA");
    await assert.rejects(changeOrderStatus(db, "ana", { orderId, status: "CANCELADO" }), code("failed-precondition"));
    assert.equal(await changeOrderStatus(db, "leo", { orderId, status: "CANCELADO" }), "CANCELADO");
  });

  it("ninguém age no pedido dos outros nem pula etapas", async () => {
    const { orderId } = await placeOrder(db, new SpyGateway(), ana, request(), now);
    await assert.rejects(changeOrderStatus(db, "zed", { orderId, status: "CANCELADO" }), code("permission-denied"));
    await assert.rejects(requestOrderRefund(db, "leo", { orderId }), code("failed-precondition"));
    await assert.rejects(changeOrderStatus(db, "ana", { orderId, status: "EM_PREPARO" }), code("failed-precondition"));
    await assert.rejects(changeOrderStatus(db, "leo", { orderId, status: "CONCLUIDO" }), code("failed-precondition"));
    await assert.rejects(changeOrderStatus(db, "leo", { orderId, status: "ATRASADO" }), code("failed-precondition"));
    await assert.rejects(changeOrderStatus(db, "ana", { orderId: "x", status: "CANCELADO" }), code("permission-denied"));
    await assert.rejects(changeOrderStatus(db, "ana", { orderId, status: "GRATIS" }), code("invalid-argument"));
  });

  it("dois toques ao mesmo tempo só valem uma vez", async () => {
    const { orderId } = await placeOrder(db, new SpyGateway(), ana, request(), now);
    const results = await Promise.allSettled([
      requestOrderRefund(db, "ana", { orderId }),
      changeOrderStatus(db, "leo", { orderId, status: "EM_PREPARO" }),
    ]);
    // Se o aceite vencer, o cancelamento falha. Se o cancelamento vencer, o aceite falha.
    assert.equal(results.filter((result) => result.status === "fulfilled").length, 1);
  });
});

describe("alerta da loja", () => {
  it("avisa os aparelhos e apaga os que não existem mais", async () => {
    const devices = db.collection("stores/loja/devices");
    await devices.doc("vivo").set({ updatedAt: now });
    await devices.doc("morto").set({ updatedAt: daysAgo(1) });
    const { orderId } = await placeOrder(db, new SpyGateway(), ana, request(), now);

    const sent: FidMulticastMessage[] = [];
    const messaging = {
      sendEachForMulticast: (message: FidMulticastMessage) => {
        sent.push(message);
        const responses = message.fids.map((fid) =>
          fid === "vivo"
            ? { success: true }
            : { success: false, error: { code: "messaging/installation-id-not-registered" } },
        );
        return Promise.resolve({ responses, successCount: 1, failureCount: 1 } as BatchResponse);
      },
    };
    assert.equal(await notifyStore(db, messaging, orderId, await read(orderId)), 1);
    assert.deepEqual(sent[0]?.fids, ["vivo", "morto"]);
    assert.equal(sent[0]?.data?.ownerId, "leo");
    assert.deepEqual((await devices.get()).docs.map((device) => device.id), ["vivo"]);
  });
});
