import type { Timestamp } from "firebase-admin/firestore";
import type { OrderStatus } from "./orderStatus";

// Formato dos documentos do Firestore. No app, a leitura fica em FirestoreMappers.kt.

export const Collections = {
  users: "users",
  stores: "stores",
  menuItems: "menuItems",
  devices: "devices",
  orders: "orders",
  paymentEvents: "paymentEvents",
} as const;

export type DeliveryType = "ENTREGA" | "RETIRADA";
export type PaymentMethod = "PIX" | "CREDIT_CARD";

export interface StoreDoc {
  ownerId: string;
  name: string;
  isOpen: boolean;
  deliveryFee: number;
  deliveryMaxMinutes: number;
  createdAt?: Timestamp;
  promoFreeUntil?: Timestamp;
}

export interface MenuItemDoc {
  name: string;
  price: number;
  promoPrice?: number | null;
  isAvailable?: boolean;
  options?: { id: string; name: string; price: number; maxQuantity?: number }[];
}

export interface OrderItemDoc {
  menuItemId: string;
  name: string;
  unitPrice: number;
  quantity: number;
  note: string;
  options: { name: string; unitPrice: number; quantity: number }[];
}

export type PaymentStatus = "PENDING" | "PAID" | "FAILED" | "REFUND_PENDING" | "REFUNDED";

export interface PaymentDoc {
  provider: string;
  status: PaymentStatus;
  chargeId: string | null;
  /** Código "copia e cola" do Pix, enquanto o pagamento é esperado. */
  pixCopyPaste: string | null;
  refundId?: string;
}

export interface OrderDoc {
  customerId: string;
  customerName: string;
  storeId: string;
  storeName: string;
  items: OrderItemDoc[];
  deliveryType: DeliveryType;
  deliveryAddress: string;
  paymentMethod: PaymentMethod;
  subtotal: number;
  deliveryFee: number;
  total: number;
  commissionAmount: number;
  status: OrderStatus;
  /** Ausente nos pedidos anteriores às Cloud Functions. */
  payment?: PaymentDoc;
  createdAt: Timestamp;
  estimatedDeliveryAt: Timestamp;
}

/** Número curto do pedido, igual ao mostrado no app. */
export function shortCode(orderId: string): string {
  return orderId.slice(-5).toUpperCase();
}
