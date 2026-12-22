// Enche o servidor de teste com lojas, cardápios e pedidos fictícios. Uso: .\testar-no-pc.ps1 -Popular
// Só fala com os emuladores deste PC e nunca apaga nem altera o que já existe.
import { initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getFirestore, Timestamp } from "firebase-admin/firestore";
import { changeOrderStatus } from "../lib/orders/changeStatus.js";
import { placeOrder } from "../lib/orders/createOrder.js";
import { isDelayed } from "../lib/orders/delayedOrders.js";
import { MockPaymentGateway } from "../lib/payments/mockGateway.js";

process.env.FIRESTORE_EMULATOR_HOST ??= "127.0.0.1:8080";
process.env.FIREBASE_AUTH_EMULATOR_HOST ??= "127.0.0.1:9099";
for (const name of ["FIRESTORE_EMULATOR_HOST", "FIREBASE_AUTH_EMULATOR_HOST"]) {
  if (!process.env[name].startsWith("127.0.0.1:")) throw new Error(`${name} precisa apontar para este PC.`);
}

initializeApp({ projectId: "demo-guarafood" });
const auth = getAuth();
const db = getFirestore();
const gateway = new MockPaymentGateway();

const PASSWORD = "123456"; // contas que só existem no emulador
const MINUTE = 60_000;
const DAY = 24 * 60 * MINUTE;
const now = Date.now();

const option = (id, name, price, maxQuantity = 3) => ({ id, name, price, maxQuantity });
const burger = [option("queijo", "Queijo extra", 300), option("bacon", "Bacon", 400), option("ovo", "Ovo", 200), option("sem-cebola", "Sem cebola", 0, 1)];
const pastel = [option("coalho", "Queijo de coalho extra", 300), option("catupiry", "Catupiry", 250), option("sem-azeitona", "Sem azeitona", 0, 1)];
const pizza = [option("borda", "Borda recheada", 800, 1), option("mussarela", "Mussarela extra", 500), option("sem-cebola", "Sem cebola", 0, 1)];
const acai = [option("ninho", "Leite em pó extra", 200), option("morango", "Morango", 300), option("pacoca", "Paçoca", 150)];
const drink = [option("sem-gelo", "Sem gelo", 0, 1), option("sem-acucar", "Sem açúcar", 0, 1)];

/** [id, nome, descrição, preço, promoção, categoria, seção, pedidos, adicionais, tem vídeo] */
const stores = [
  {
    id: "guara-burguer", owner: "Léo Andrade", name: "Guará Burguer", neighborhood: "Centro", address: "Av. Fictícia, 120", category: "LANCHES",
    rating: 4.9, reviewCount: 210, minutes: [25, 40], fee: 500, days: 45,
    menu: [
      ["x-guara", "X-Guará Especial", "Pão brioche, blend 150 g, muito queijo, bacon crocante e molho da casa", 1990, 1790, "LANCHES", "Hambúrgueres", 320, burger, true],
      ["x-salada", "X-Salada", "Pão, blend 120 g, queijo, alface, tomate e maionese verde", 1500, null, "LANCHES", "Hambúrgueres", 85, burger, false],
      ["combo-guara", "Super Combo Guará", "X-Burguer, batata frita média e refrigerante", 2800, null, "LANCHES", "Combos", 180, burger, true],
      ["combo-casal", "Combo Casal", "Dois X-Guará, batata grande e dois refrigerantes", 5490, 4990, "LANCHES", "Combos", 64, burger, false],
      ["batata-suprema", "Batata Suprema", "Batata frita com cheddar e bacon", 1400, null, "LANCHES", "Porções", 74, [], true],
      ["refri-lata", "Refrigerante lata", "350 ml, bem gelado", 600, null, "BEBIDAS", "Bebidas", 88, [], false],
    ],
  },
  {
    id: "o-rei-do-pastel", owner: "Rita Moura", name: "O Rei do Pastel", neighborhood: "Centro", address: "Rua Inventada, 45", category: "PASTEL",
    rating: 4.8, reviewCount: 190, minutes: [20, 35], fee: 500, days: 60,
    menu: [
      ["pastel-carne", "Pastel de Carne", "Carne moída temperada e massa crocante", 900, null, "PASTEL", "Pastéis", 275, pastel, true],
      ["pastel-guarabira", "Pastel de Guarabira", "Carne, queijo de coalho e catupiry", 1200, null, "PASTEL", "Pastéis", 160, pastel, true],
      ["combo-pastel", "Combo Pastel e Caldo", "Dois pastéis de carne e caldo de cana 400 ml", 2300, 1990, "PASTEL", "Combos", 70, pastel, false],
      ["caldo-cana", "Caldo de cana", "400 ml, moído na hora", 700, null, "BEBIDAS", "Bebidas", 96, drink, true],
    ],
  },
  {
    id: "acai-do-brejo", owner: "Caio Lins", name: "Açaí do Brejo", neighborhood: "Bairro Novo", address: "Rua Exemplo, 8", category: "ACAI",
    rating: 4.8, reviewCount: 95, minutes: [15, 25], fee: 400, days: 12,
    menu: [
      ["acai-copo", "Açaí no Copo 500 ml", "Com leite em pó, granola e banana", 1500, null, "ACAI", "Copos", 240, acai, true],
      ["acai-barca", "Barca de Açaí", "Serve duas pessoas, com cinco acompanhamentos", 3490, 2990, "ACAI", "Barcas", 58, acai, true],
    ],
  },
  {
    id: "pizzaria-central", owner: "Bruna Reis", name: "Pizzaria Central", neighborhood: "Centro", address: "Praça Imaginária, 3", category: "PIZZA",
    rating: 4.7, reviewCount: 140, minutes: [35, 50], fee: 600, days: 90,
    menu: [
      ["pizza-sertaneja", "Pizza Sertaneja", "Carne de sol, queijo de coalho e cebola roxa", 4590, null, "PIZZA", "Pizzas", 205, pizza, true],
      ["pizza-calabresa", "Pizza de Calabresa", "Calabresa fatiada, cebola e orégano", 3990, 3490, "PIZZA", "Pizzas", 132, pizza, true],
      ["refri-2l", "Refrigerante 2 litros", "Garrafa bem gelada", 1200, null, "BEBIDAS", "Bebidas", 90, [], false],
    ],
  },
  {
    id: "sucos-da-serra", owner: "Davi Melo", name: "Sucos da Serra", neighborhood: "Nordeste", address: "Rua do Teste, 77", category: "BEBIDAS",
    rating: 4.6, reviewCount: 62, minutes: [15, 30], fee: 500, days: 5, isClosed: true,
    menu: [
      ["suco-caja", "Suco de Cajá", "500 ml, feito com a polpa da fruta", 800, null, "BEBIDAS", "Sucos", 110, drink, true],
      ["suco-acerola", "Suco de Acerola", "500 ml, com ou sem açúcar", 750, null, "BEBIDAS", "Sucos", 47, drink, false],
    ],
  },
];

/** Minutos atrás, cliente, loja, itens [id, quantidade, adicionais, observação], etapas e pagamento. */
const ACCEPT = ["EM_PREPARO"];
const SEND = [...ACCEPT, "DESPACHADO"];
const DONE = [...SEND, "CONCLUIDO"];
const today = [
  [4, "Pedro Alves", "guara-burguer", [["combo-casal", 1, ["bacon"], "Um sem cebola"]], [], "PIX"],
  [9, "Lia Costa", "guara-burguer", [["x-guara", 2, ["queijo", "ovo"]], ["refri-lata", 2]], [], "CREDIT_CARD"],
  [18, "Rafa Nunes", "guara-burguer", [["combo-guara", 1], ["batata-suprema", 1]], ACCEPT, "PIX"],
  [27, "Marina Souza", "guara-burguer", [["x-guara", 1, ["bacon"], "Ponto da carne bem passado"], ["batata-suprema", 1]], SEND, "PIX"],
  [62, "Tiago Lima", "guara-burguer", [["x-salada", 3]], SEND, "CREDIT_CARD"],
  [75, "Lia Costa", "guara-burguer", [["combo-guara", 2]], DONE, "PIX"],
  [96, "Rafa Nunes", "guara-burguer", [["x-guara", 3], ["refri-lata", 3]], DONE, "CREDIT_CARD"],
  [118, "Tiago Lima", "guara-burguer", [["combo-casal", 2]], DONE, "PIX"],
  [140, "Pedro Alves", "guara-burguer", [["x-salada", 1], ["batata-suprema", 1]], DONE, "PIX"],
  [70, "Marina Souza", "pizzaria-central", [["pizza-sertaneja", 1, ["borda"]]], ACCEPT, "CREDIT_CARD"],
];
const people = ["Lia Costa", "Pedro Alves", "Rafa Nunes", "Tiago Lima"];
const dishes = [[["x-guara", 2]], [["combo-guara", 1], ["batata-suprema", 1]], [["combo-casal", 1]], [["x-salada", 2], ["refri-lata", 2]]];
const lastDays = Array.from({ length: 16 }, (_, i) => [
  (1 + (i % 12)) * 24 * 60 + i * 11, people[i % 4], "guara-burguer", dishes[(i * 3) % 4], DONE, i % 3 ? "PIX" : "CREDIT_CARD",
]);
const older = [
  [2 * 24 * 60, "Marina Souza", "acai-do-brejo", [["acai-barca", 1, ["morango"]]], DONE, "PIX"],
  [4 * 24 * 60, "Marina Souza", "o-rei-do-pastel", [["pastel-guarabira", 3], ["caldo-cana", 1]], ["CANCELADO"], "PIX"],
];

if ((await db.collection("stores").doc(stores[0].id).get()).exists) {
  console.log("Os dados fictícios já estão no servidor de teste. Nada foi mudado.");
  process.exit(0);
}

const emailOf = (name) =>
  `${name.split(" ")[0].normalize("NFD").replace(/[^A-Za-z]/g, "").toLowerCase()}.demo@example.com`;

async function createUser(name, storeId) {
  const email = emailOf(name);
  const { uid } = await auth.createUser({ email, password: PASSWORD, displayName: name });
  await db.collection("users").doc(uid).set({ name, email, role: storeId ? "MERCHANT" : "CUSTOMER", ...(storeId && { storeId }) });
  return { id: uid, email };
}

const owners = {};
for (const store of stores) {
  const owner = (owners[store.id] = await createUser(store.owner, store.id));
  const ref = db.collection("stores").doc(store.id);
  const batch = db.batch();
  batch.create(ref, {
    ownerId: owner.id, name: store.name, neighborhood: store.neighborhood, address: store.address, phone: "(83) 90000-0000",
    category: store.category, rating: store.rating, reviewCount: store.reviewCount, deliveryMinMinutes: store.minutes[0],
    deliveryMaxMinutes: store.minutes[1], deliveryFee: store.fee, isOpen: !store.isClosed,
    createdAt: Timestamp.fromMillis(now - store.days * DAY),
  });
  batch.create(ref.collection("private").doc("payout"), { pixKey: owner.email });
  for (const [id, name, description, price, promoPrice, category, section, orderCount, options, hasVideo] of store.menu) {
    batch.create(ref.collection("menuItems").doc(id), {
      storeId: store.id, name, description, price, promoPrice, category, section, orderCount, options, isAvailable: true,
      photoUrl: null, videoUrl: hasVideo ? "https://example.com/video-ficticio.mp4" : null, // o player ainda só simula
    });
  }
  await batch.commit();
}

let late = 0;
const customers = {};
for (const name of ["Marina Souza", ...people]) customers[name] = await createUser(name);

for (const [minutesAgo, name, storeId, items, steps, paymentMethod] of [...older, ...lastDays, ...today]) {
  const customer = customers[name];
  const { orderId } = await placeOrder(
    db, gateway, customer,
    {
      storeId, deliveryType: "ENTREGA", address: "Rua Fictícia, 100 - Centro", paymentMethod,
      items: items.map(([id, quantity, options = [], note = ""]) => ({
        id, quantity, note, options: options.map((option) => ({ id: option, quantity: 1 })),
      })),
    },
    Timestamp.fromMillis(now - minutesAgo * MINUTE),
  );
  for (const status of steps) await changeOrderStatus(db, owners[storeId].id, { orderId, status });

  // O agendador não roda nos emuladores, então o atraso é marcado aqui, e só nos pedidos deste script.
  const order = db.collection("orders").doc(orderId);
  if (isDelayed((await order.get()).data(), Timestamp.now())) {
    await order.update({ status: "ATRASADO" });
    late++;
  }
}

console.log(`Pronto: ${stores.length} lojas e ${older.length + lastDays.length + today.length} pedidos fictícios, ${late} atrasados.`);
console.log(`Lojista: ${emailOf(stores[0].owner)}   Cliente: ${emailOf("Marina Souza")}   Senha: ${PASSWORD}`);
process.exit(0);
