import { HttpsError } from "firebase-functions/https";
import type { MenuItemDoc, OrderItemDoc, StoreDoc } from "./documents";
import type { OrderRequest, RequestedItem } from "./orderRequest";

export interface PricedOrder {
  items: OrderItemDoc[];
  subtotal: number;
  deliveryFee: number;
  total: number;
}

const MAX_TOTAL_CENTS = 10_000_000;

/** Soma o pedido só com os preços do cardápio gravado no Firestore. */
export function priceOrder(request: OrderRequest, store: StoreDoc, menu: Map<string, MenuItemDoc>): PricedOrder {
  const items = request.items.map((item) => priceItem(item, menu.get(item.id)));
  const subtotal = items.reduce((sum, item) => sum + itemTotal(item), 0);
  const deliveryFee = request.deliveryType === "ENTREGA" ? cents(store.deliveryFee) : 0;
  const total = subtotal + deliveryFee;
  if (subtotal <= 0 || total > MAX_TOTAL_CENTS) {
    throw new HttpsError("failed-precondition", "O valor deste pedido não é aceito.");
  }
  return { items, subtotal, deliveryFee, total };
}

function priceItem(requested: RequestedItem, item: MenuItemDoc | undefined): OrderItemDoc {
  if (!item || item.isAvailable === false) {
    throw new HttpsError("failed-precondition", "Um item da sacola não está mais disponível. Confira e tente de novo.");
  }
  const options = requested.options.map(({ id, quantity }) => {
    const option = item.options?.find((candidate) => candidate.id === id);
    if (!option || quantity > (option.maxQuantity ?? 1)) {
      throw new HttpsError("failed-precondition", `Os adicionais de ${item.name} mudaram. Confira e tente de novo.`);
    }
    return { name: option.name, unitPrice: cents(option.price), quantity };
  });
  return {
    menuItemId: requested.id,
    name: item.name,
    unitPrice: cents(item.promoPrice ?? item.price),
    quantity: requested.quantity,
    note: requested.note,
    options,
  };
}

function itemTotal(item: OrderItemDoc): number {
  const options = item.options.reduce((sum, option) => sum + option.unitPrice * option.quantity, 0);
  return (item.unitPrice + options) * item.quantity;
}

/** Um preço corrompido no banco interrompe o pedido, em vez de virar uma cobrança errada. */
function cents(value: unknown): number {
  if (typeof value !== "number" || !Number.isInteger(value) || value < 0) {
    throw new HttpsError("internal", "Preço inválido no cardápio.");
  }
  return value;
}
