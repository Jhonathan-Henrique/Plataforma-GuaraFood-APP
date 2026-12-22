import { HttpsError } from "firebase-functions/https";
import type { DeliveryType, PaymentMethod } from "./documents";

/** O que o app pode informar. Preços, taxa e comissão nunca vêm daqui: são lidos e calculados no servidor. */
export interface OrderRequest {
  storeId: string;
  items: RequestedItem[];
  deliveryType: DeliveryType;
  address: string;
  paymentMethod: PaymentMethod;
  /** Identifica a tentativa, para um reenvio após queda da internet não criar nem cobrar dois pedidos. */
  requestId: string | null;
}

export interface RequestedItem {
  id: string;
  quantity: number;
  options: { id: string; quantity: number }[];
  note: string;
}

const MAX_ITEMS = 50;
const MAX_OPTIONS = 30;
const MAX_QUANTITY = 99;
const MAX_NOTE = 140;
const MAX_ADDRESS = 160;

export function parseOrderRequest(data: unknown): OrderRequest {
  const body = asRecord(data, "pedido");
  const deliveryType = oneOf(body.deliveryType, ["ENTREGA", "RETIRADA"] as const, "deliveryType");
  const address = deliveryType === "ENTREGA" ? text(body.address, MAX_ADDRESS, "address") : "";
  if (deliveryType === "ENTREGA" && address === "") {
    throw new HttpsError("invalid-argument", "Informe o endereço de entrega.");
  }
  return {
    storeId: documentId(body.storeId, "storeId"),
    items: list(body.items, 1, MAX_ITEMS, "items").map(parseItem),
    deliveryType,
    address,
    paymentMethod: oneOf(body.paymentMethod, ["PIX", "CREDIT_CARD"] as const, "paymentMethod"),
    requestId: body.requestId == null ? null : documentId(body.requestId, "requestId"),
  };
}

function parseItem(value: unknown): RequestedItem {
  const item = asRecord(value, "items");
  const options = list(item.options ?? [], 0, MAX_OPTIONS, "options").map((option) => {
    const { id, quantity } = asRecord(option, "options");
    return { id: documentId(id, "options.id"), quantity: count(quantity, "options.quantity") };
  });
  if (new Set(options.map((option) => option.id)).size !== options.length) throw invalid("options");
  return {
    id: documentId(item.id, "items.id"),
    quantity: count(item.quantity, "items.quantity"),
    options,
    note: text(item.note ?? "", MAX_NOTE, "note"),
  };
}

export function documentId(value: unknown, field: string): string {
  // Uma barra levaria a outro documento do banco; "." e ".." são nomes reservados.
  if (typeof value !== "string" || !/^[^/]{1,128}$/.test(value) || /^\.{1,2}$/.test(value)) throw invalid(field);
  return value;
}

function asRecord(value: unknown, field: string): Record<string, unknown> {
  if (typeof value !== "object" || value === null || Array.isArray(value)) throw invalid(field);
  return value as Record<string, unknown>;
}

function list(value: unknown, min: number, max: number, field: string): unknown[] {
  if (!Array.isArray(value) || value.length < min || value.length > max) throw invalid(field);
  return value;
}

function text(value: unknown, maxLength: number, field: string): string {
  if (typeof value !== "string" || value.length > maxLength) throw invalid(field);
  return value.trim();
}

function count(value: unknown, field: string): number {
  if (typeof value !== "number" || !Number.isInteger(value) || value < 1 || value > MAX_QUANTITY) throw invalid(field);
  return value;
}

function oneOf<T extends string>(value: unknown, allowed: readonly T[], field: string): T {
  const match = allowed.find((option) => option === value);
  if (match === undefined) throw invalid(field);
  return match;
}

function invalid(field: string): HttpsError {
  return new HttpsError("invalid-argument", `Pedido inválido (${field}). Atualize o app e tente de novo.`);
}
