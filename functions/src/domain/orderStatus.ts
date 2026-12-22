export const ORDER_STATUSES = [
  "AGUARDANDO_PAGAMENTO",
  "PAGO_AGUARDANDO_LOJA",
  "EM_PREPARO",
  "DESPACHADO",
  "ATRASADO",
  "ESTORNO_PENDENTE_LOJA",
  "CONCLUIDO",
  "CANCELADO",
] as const;

export type OrderStatus = (typeof ORDER_STATUSES)[number];
export type OrderActor = "CLIENTE" | "LOJA" | "SISTEMA";

type Steps = Partial<Record<OrderStatus, OrderActor[]>>;

/** Quem pode levar o pedido de uma etapa a outra. Igual a OrderStatus.kt; mude os dois juntos. */
const TRANSITIONS: Record<OrderStatus, Steps> = {
  AGUARDANDO_PAGAMENTO: { PAGO_AGUARDANDO_LOJA: ["SISTEMA"], CANCELADO: ["SISTEMA"] },
  PAGO_AGUARDANDO_LOJA: { EM_PREPARO: ["LOJA"], CANCELADO: ["CLIENTE", "LOJA"] },
  EM_PREPARO: { DESPACHADO: ["LOJA"], CANCELADO: ["LOJA"], ATRASADO: ["SISTEMA"] },
  DESPACHADO: { CONCLUIDO: ["CLIENTE", "LOJA"], ATRASADO: ["SISTEMA"] },
  ATRASADO: { CONCLUIDO: ["CLIENTE", "LOJA"], ESTORNO_PENDENTE_LOJA: ["CLIENTE"], CANCELADO: ["LOJA"] },
  ESTORNO_PENDENTE_LOJA: { CANCELADO: ["LOJA"], CONCLUIDO: ["LOJA"] },
  CONCLUIDO: {},
  CANCELADO: {},
};

export function canChangeStatus(from: OrderStatus, to: OrderStatus, actor: OrderActor): boolean {
  return TRANSITIONS[from][to]?.includes(actor) ?? false;
}

/** O que acontece quando o cliente pede o dinheiro de volta: cancela na hora ou abre a análise da loja. */
export function refundStep(status: OrderStatus): OrderStatus | null {
  if (canChangeStatus(status, "CANCELADO", "CLIENTE")) return "CANCELADO";
  if (canChangeStatus(status, "ESTORNO_PENDENTE_LOJA", "CLIENTE")) return "ESTORNO_PENDENTE_LOJA";
  return null;
}

export function isOrderStatus(value: unknown): value is OrderStatus {
  return (ORDER_STATUSES as readonly unknown[]).includes(value);
}
