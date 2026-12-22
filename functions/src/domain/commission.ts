// Comissão do GuaraFood sobre o subtotal dos itens. O app repete estas contas em CommissionPolicy.kt só para exibir;
// o valor que vale é o calculado aqui. Todo valor em dinheiro é inteiro, em centavos.

const PERCENT = 10;
const MIN_CENTS = 100;
export const FREE_DAYS = 30;

const DAY_MILLIS = 24 * 60 * 60 * 1000;

export interface PromoDates {
  createdAtMillis?: number | undefined;
  /** Isenção concedida à parte. Só o servidor ou o Console do Firebase gravam este campo. */
  promoFreeUntilMillis?: number | undefined;
}

/** Grátis nos 30 primeiros dias da loja, ou até promoFreeUntil, o que terminar depois. */
export function isCommissionFree(store: PromoDates, nowMillis: number): boolean {
  const trialEnd = store.createdAtMillis === undefined ? 0 : store.createdAtMillis + FREE_DAYS * DAY_MILLIS;
  return nowMillis < Math.max(trialEnd, store.promoFreeUntilMillis ?? 0);
}

/** 10%, arredondado ao centavo, com mínimo de R$ 1,00 e sem teto. */
export function commissionCents(subtotalCents: number, isFree: boolean): number {
  if (isFree) return 0;
  const rounded = Math.floor((subtotalCents * PERCENT + 50) / 100);
  return Math.max(MIN_CENTS, rounded);
}
