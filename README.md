<div align="center">

<img src="docs/logo.png" alt="Logo do GuaraFood" width="110">

# GuaraFood — Plataforma de Delivery

**O delivery de Guarabira-PB em um só app:<br>o cliente pede em poucos toques e o lojista cuida de pedidos, cardápio e financeiro pelo celular.**

![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-UI-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![Material 3](https://img.shields.io/badge/Material_3-Design-757575?style=flat-square&logo=materialdesign&logoColor=white)
![Firebase](https://img.shields.io/badge/Firebase-Auth_%7C_Firestore_%7C_Functions_%7C_FCM-DD2C00?style=flat-square&logo=firebase&logoColor=white)
![TypeScript](https://img.shields.io/badge/TypeScript-Cloud_Functions-3178C6?style=flat-square&logo=typescript&logoColor=white)
![Android](https://img.shields.io/badge/Android-minSdk_24-3DDC84?style=flat-square&logo=android&logoColor=white)

[Telas](#telas) • [Funcionalidades](#principais-funcionalidades) • [Arquitetura](#arquitetura-e-tecnologias) • [Regras de negócio](#regras-de-negócio) • [Como rodar](#como-rodar-localmente) • [Autor](#autor)

<img src="docs/capa.png" alt="GuaraFood: página da loja, tela inicial e painel do lojista" width="100%">

</div>

## Visão geral

O **GuaraFood** é uma plataforma de delivery pensada para os restaurantes de Guarabira, na Paraíba, com uma taxa simples e visível: **10% por pedido** e 30 dias grátis para cada loja nova.

O mesmo app atende **dois públicos**:

- **Cliente:** vê lojas e cardápios sem precisar de conta, monta a sacola e acompanha o pedido.
- **Lojista:** cadastra a loja, recebe os pedidos, edita o cardápio e vê quanto vendeu e quanto pagou de comissão.

**Destaques técnicos**

- **O servidor decide o dinheiro:** o app envia só os itens. Preços, taxa de entrega, comissão e total são calculados nas [Cloud Functions](functions/src/orders/createOrder.ts).
- **Pedido sem duplicar:** cada tentativa tem um identificador, então repetir o envio após uma queda da internet não cria nem cobra dois pedidos.
- **Etapas protegidas:** cada mudança de status confere quem está pedindo (cliente, loja ou sistema) dentro de uma transação.
- **Pagamento plugável:** um provedor real entra pela interface [`PaymentGatewayService`](functions/src/payments/gateway.ts), já com divisão de valores, webhook e estorno.
- **Teste completo sem custo:** app, login, banco e funções rodam no próprio PC, com os emuladores do Firebase.

> **Situação do projeto:** em desenvolvimento. O pagamento é **simulado** (nenhum valor é cobrado ou repassado) e os vídeos do cardápio ainda são uma demonstração do player.

## Telas

### Cliente

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/inicio.png" width="165" alt="Tela inicial com categorias, mais pedidos e ranking"><br><sub><b>Início</b></sub></td>
    <td align="center"><img src="docs/screenshots/loja.png" width="165" alt="Página da loja com vídeos e cardápio"><br><sub><b>Loja e cardápio</b></sub></td>
    <td align="center"><img src="docs/screenshots/video_cardapio.png" width="165" alt="Item do cardápio em tela cheia"><br><sub><b>Vídeos do cardápio</b></sub></td>
    <td align="center"><img src="docs/screenshots/item_adicionais.png" width="165" alt="Item com adicionais e observação"><br><sub><b>Adicionais</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/sacola.png" width="165" alt="Sacola com endereço, pagamento e total"><br><sub><b>Sacola</b></sub></td>
    <td align="center"><img src="docs/screenshots/login.png" width="165" alt="Login pedido só ao finalizar a compra"><br><sub><b>Login ao finalizar</b></sub></td>
    <td align="center"><img src="docs/screenshots/pedidos_cliente.png" width="165" alt="Acompanhamento dos pedidos"><br><sub><b>Acompanhar pedido</b></sub></td>
    <td align="center"><img src="docs/screenshots/ranking.png" width="165" alt="Ranking das lojas por avaliação"><br><sub><b>Ranking das lojas</b></sub></td>
  </tr>
</table>

### Lojista

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/lojista_pedidos.png" width="165" alt="Pedidos novos, em preparo, despachados e concluídos"><br><sub><b>Pedidos</b></sub></td>
    <td align="center"><img src="docs/screenshots/lojista_cardapio.png" width="165" alt="Cardápio com itens que podem ser pausados"><br><sub><b>Meu cardápio</b></sub></td>
    <td align="center"><img src="docs/screenshots/lojista_financeiro.png" width="165" alt="Vendas, comissão e valor líquido"><br><sub><b>Financeiro</b></sub></td>
  </tr>
</table>

<div align="center"><sub>Capturas feitas em emulador, com lojas, pessoas e pedidos fictícios.</sub></div>

## Principais funcionalidades

<table>
<tr>
<th width="50%">Área do Cliente</th>
<th width="50%">Área do Lojista</th>
</tr>
<tr>
<td valign="top">

- Navegação livre, com login só para finalizar o pedido ou abrir o perfil
- Categorias, itens mais pedidos e ranking das lojas
- Busca por lanche ou restaurante
- Cardápio por seções, com promoções e player de vídeos curtos (demonstração)
- Adicionais, ajustes e observação para a cozinha
- Entrega ou retirada na loja
- Pix ou cartão de crédito (simulados)
- Comissão da loja mostrada antes de pedir
- Status do pedido em tempo real
- Cancelamento até o aceite e pedido de estorno em caso de atraso
- Login com e-mail e senha ou com Google

</td>
<td valign="top">

- Cadastro da loja pelo próprio app
- Botão para abrir e fechar a loja
- Pedidos separados por etapa, com contadores
- Aceitar, despachar, concluir ou cancelar
- Análise de pedidos de estorno
- Aviso de pedido novo com som, via FCM
- Cadastro, edição e pausa de itens do cardápio
- Preço promocional e adicionais por item
- Financeiro do dia e do mês: bruto, comissão e líquido
- Detalhe da comissão em cada venda

</td>
</tr>
</table>

## Arquitetura e tecnologias

O app lê o Firestore em tempo real, mas **não grava pedidos**: toda compra e toda mudança de status passam pelas Cloud Functions.

```mermaid
flowchart LR
    UI["Telas<br/>Jetpack Compose"] -->|ações| VM["ViewModels<br/>StateFlow"]
    VM -->|estado| UI
    VM <--> R["Repositórios"]
    DB[("Firestore")] -->|tempo real| R
    R -->|"loja e cardápio<br/>(regras de segurança)"| DB
    R -->|"pedidos"| CF["Cloud Functions<br/>TypeScript"]
    CF --> DB
    CF <--> PG["Pagamento<br/>(simulado)"]
    CF -->|FCM| N["Aviso ao lojista"]
```

| Área | O que foi usado |
| --- | --- |
| **Linguagens** | Kotlin (app) e TypeScript (servidor) |
| **Interface** | Jetpack Compose, Material 3 e Navigation Compose |
| **Arquitetura** | MVVM, repositórios, Coroutines e Flow, com injeção de dependências manual |
| **Autenticação** | Firebase Auth com e-mail e senha, e Google via Credential Manager |
| **Dados** | Cloud Firestore com regras de segurança e índices versionados |
| **Servidor** | Cloud Functions em Node 24: pedidos, webhook, estorno, atrasos e avisos |
| **Notificações** | Firebase Cloud Messaging |
| **Build** | Gradle Kotlin DSL, version catalog e configuration cache |

**Boas práticas aplicadas**

- **Dinheiro em centavos inteiros**, do cardápio ao financeiro, para não acumular erro de arredondamento.
- **Regras do Firestore restritivas:** [`firestore.rules`](firestore.rules) confere dono, campos, tipos e limites. Pedidos são somente leitura para o app.
- **Sem segredos no código:** o token do webhook fica no Secret Manager, e o `google-services.json` não é versionado.
- **Testes:** 91 testes no app e 39 no servidor, 12 deles contra o emulador do Firestore.

## Regras de negócio

| Regra | Como funciona |
| --- | --- |
| **Comissão** | 10% do subtotal dos itens, com mínimo de R$ 1,00. A taxa de entrega fica fora da conta |
| **Loja nova** | 30 dias sem comissão |
| **Cancelamento** | O cliente cancela sozinho até a loja aceitar |
| **Atraso** | Passados 15 minutos do prazo, o pedido vira "Atrasado" e o cliente pode pedir estorno |
| **Estorno** | Depois do aceite, a loja analisa: aprova ou contesta |

```mermaid
stateDiagram-v2
    state "Aguardando pagamento" as AP
    state "Pago, aguardando a loja" as PA
    state "Em preparo" as EP
    state "Despachado" as DE
    state "Atrasado" as AT
    state "Estorno em análise" as ES
    state "Concluído" as CO
    state "Cancelado" as CA
    [*] --> AP
    AP --> PA: pagamento confirmado
    AP --> CA: pagamento recusado
    PA --> EP: loja aceita
    PA --> CA: cliente ou loja
    EP --> DE: loja despacha
    EP --> AT: passou do prazo
    EP --> CA: loja
    DE --> CO: entregue
    DE --> AT: passou do prazo
    AT --> CO: entregue
    AT --> ES: cliente pede estorno
    AT --> CA: loja
    ES --> CA: loja aprova
    ES --> CO: loja contesta
    CO --> [*]
    CA --> [*]
```

## Estrutura de pastas

```text
app/src/
├── main/java/com/guarafood/app/
│   ├── MainActivity.kt
│   ├── data/
│   │   ├── AppContainer.kt  # criação dos repositórios
│   │   ├── model/           # modelos e regras: comissão, etapas do pedido, financeiro
│   │   └── repository/      # Firebase, sacola e lojas fictícias
│   ├── notifications/       # aviso de pedido novo
│   └── ui/
│       ├── components/      # cards, formulários e formatação
│       ├── navigation/      # rotas e barra inferior
│       ├── screens/         # home, search, store, product, cart, orders, profile, auth, merchant
│       └── theme/           # cores e tipografia
├── local/                   # versão "GuaraFood Teste", ligada aos emuladores
└── test/                    # testes unitários

functions/
├── src/
│   ├── domain/              # preço, comissão e etapas do pedido
│   ├── orders/              # criação, mudança de status e atrasos
│   ├── payments/            # interface do provedor, simulação, webhook e estorno
│   └── notifications/       # aviso ao lojista
├── scripts/popular.mjs      # lojas e pedidos fictícios
└── test/                    # testes unitários e com emulador

firestore.rules              # regras de segurança do banco
testar-no-pc.ps1             # servidor de teste no Windows
```

## Como rodar localmente

**Você precisa de:** Android Studio recente, com o Android SDK 37. Para o servidor de teste, também Windows e Node.js 24 ou mais novo.

```bash
git clone https://github.com/Jhonathan-Henrique/Plataforma-GuaraFood-APP.git
```

### Só ver o app

Abra a pasta no Android Studio e clique em **Run ▶**. Sem configurar nada, o app mostra lojas fictícias, com o login desligado.

### Testar tudo no PC, sem conta no Firebase

1. **Ligue o servidor de teste.** Na primeira vez, ele baixa as dependências.

   ```powershell
   powershell -ExecutionPolicy Bypass -File .\testar-no-pc.ps1
   ```

2. **Crie os dados fictícios** em outra janela do PowerShell:

   ```powershell
   powershell -ExecutionPolicy Bypass -File .\testar-no-pc.ps1 -Popular
   ```

3. **Instale o "GuaraFood Teste"** no emulador ou no celular conectado:

   ```powershell
   .\gradlew.bat :app:installLocal
   ```

4. **Entre com uma conta de teste.** Elas só existem no seu PC, com a senha `123456`:

   | Papel | E-mail |
   | --- | --- |
   | Lojista | `leo.demo@example.com` |
   | Cliente | `marina.demo@example.com` |

### Usar o seu Firebase

1. Crie um projeto no [console do Firebase](https://console.firebase.google.com) e registre um app Android com o pacote `com.guarafood.app`. Para o login com Google, informe também o SHA-1 da sua chave de debug.
2. Ative o Authentication (**E-mail/senha** e **Google**) e o Cloud Firestore.
3. Coloque o seu `google-services.json` na pasta `app/`.
4. Publique as regras e os índices:

   ```bash
   npx firebase-tools deploy --only firestore --project SEU_PROJETO
   ```

> Para fazer pedidos no Firebase real, publique também as Cloud Functions, o que exige o plano Blaze. Sem elas, as telas funcionam, mas o pedido não é finalizado.

### Testes

```bash
./gradlew testDebugUnitTest lintDebug
cd functions && npm ci && npm run lint && npm test
npm run test:emulator   # precisa do Java 21 ou mais novo e da porta 8080 livre
```

## Próximos passos

- [ ] Integrar um provedor de pagamento real, com divisão automática entre loja e plataforma
- [ ] Publicar as Cloud Functions em produção
- [ ] Fotos e vídeos reais no cardápio
- [ ] Endereços salvos e cupons
- [ ] Publicação na Google Play

## Autor

**Jhonathan Henrique** — Engenheiro de Software | Desenvolvedor Android

[![GitHub](https://img.shields.io/badge/GitHub-Jhonathan--Henrique-181717?style=flat-square&logo=github&logoColor=white)](https://github.com/Jhonathan-Henrique)
