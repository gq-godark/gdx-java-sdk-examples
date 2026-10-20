# GoDark Java SDK Reference (developer / maintainer)

This is the comprehensive reference for maintainers and developers working
*inside* this repository (writing or modifying examples, reviewing the
vendored JAR, refreshing pins, etc.).

A trimmed, recipient-facing copy is maintained at
[`bundle/SDK_REFERENCE.md`](bundle/SDK_REFERENCE.md) and is the one copied
into the root of released ZIP bundles as `SDK_REFERENCE.md`. The bundle
version intentionally omits sections that recipients don't need (the
standalone-bot walkthrough, JAR layout / internals, refresh discipline, and
sourcing-from-git instructions).

> Scope: the MM examples use persistent **WebSocket encrypted trading** via
> `godark.GodarkClient`. The SDK also provides `GodarkRestClient` for Ed25519-signed
> REST, one-shot HPKE account snapshots, and encrypted
> place / modify / cancel operations. The bundle includes
> `RestClientExample` for REST auth, account reads, and public market-data
> GETs; it does not include or claim a full REST trader or REST mass-quote /
> batch wrappers. A standalone WebSocket market-data client also ships in
> the JAR but is outside the bundled examples in this distribution.
> Bundled samples place post-only `LIMIT` orders priced from a live mark.

## Quick Start

```java
import godark.GodarkClient;
import godark.GodarkException;
import godark.Types;

public class Bot {
  public static void main(String[] args) throws GodarkException {
    try (GodarkClient client =
        GodarkClient.builder()
            .baseUrl("wss://api.godark-dex.com")
            .apiKeyId("gdk_...")
            .privateKey("...")
                        .build()) {
      client.connect();
      Types.OrderAck ack =
          client.placeOrder(
              "BTC-USDC-PERP",
              "SELL",
              "LIMIT",
              "0.01",
              "999999",
              "GTC",
              false,
              null,
              null);
      client.cancelOrder(ack.orderId(), "BTC-USDC-PERP");
    }
  }
}
```

## Configuration

The **bundled Gradle examples** read credentials from `.env` / `.env.example`
(merged by the examples harness under `exchange.godark.examples.support.Dotenv`);
they do **not** read `System.getenv` for those keys.

For your **own JVM process** (a bot, a service), you normally pass credentials
from `System.getenv`, flags, or your config layer. Alternatively, if you omit
`apiKeyId` / `privateKey` on `GodarkClient.Builder`, the SDK uses
`godark.EnvFiles`: it reads the **process environment first**, then a single
`.env` file in the JVM **working directory** (`user.dir`) — not the same
multi-path merge as the bundled examples' `Dotenv`.

Typical variables:

- `GODARK_API_KEY_ID` (required) — `gdk_` plus 32 hex digits
- `GODARK_PRIVATE_KEY` or `GODARK_PRIVATE_KEY_PATH` (required) — the Ed25519 PKCS#8 PEM, or a
  path to the PEM file. A `.env` line holds one line only: use the path, or write the PEM on one
  line with literal `\n` escapes. There is no passphrase and no HMAC secret.
- `GDX_HPKE_STATIC_PUBLIC_KEY` (required for localnet/custom encrypted WebSocket trading) — 64 hex chars; aliases `GDX_HPKE_STATIC_PUBKEY`, `GODARK_HPKE_STATIC_PUBLIC_KEY`, `VITE_GDX_HPKE_STATIC_PUBKEY`
- `GODARK_ACCOUNT` (optional) — base58 fallback for custom edges that omit `account` from auth
- `GODARK_EDGE_URL` (optional host origin; client appends `/ws/v1`)

Use `.env.example` as the template when using the file-based examples layout.

### WebSocket transport defaults

`TransportConfig.DEFAULT` is tuned for long-running production clients:

| Field | Default | Meaning |
|-------|---------|---------|
| `heartbeatInterval()` | `30s` | JSON ping interval |
| `staleTimeout()` | `120s` | Absolute silence cap before disconnect |
| `missedHeartbeatLimit()` | `2` | Consecutive missed heartbeat intervals before disconnect |
| `autoReconnect` (builder) | `true` | Reconnect with backoff after unexpected disconnect |

`heartbeatInterval()` is **not** the disconnect budget. Disconnect happens when either
`staleTimeout()` is exceeded or `missedHeartbeatLimit()` consecutive heartbeat intervals
pass without inbound traffic (pong, push, or ack).

On stale disconnect the SDK emits a non-fatal `ConnectionException` via `onError` (message
contains `stale heartbeat`), closes the socket, and auto-reconnects unless you called
`disconnect()`.

```java
TransportConfig transport =
    TransportConfig.DEFAULT
        .withHeartbeatInterval(Duration.ofSeconds(30))
        .withStaleTimeout(Duration.ofSeconds(120))
        .withMissedHeartbeatLimit(2);

GodarkClient client =
    GodarkClient.builder()
        .autoReconnect(true)
        .transport(transport)
        .build();

client.onReconnect(() -> { /* channels resubscribed */ });
client.onError(
    e -> {
      // Log stale heartbeat, decrypt failures, queue overflow, etc.
    });
```

## Adding `godark` to your project

In this repository, the example Gradle module depends on the vendored uber-JAR
under `sdk/lib/`:

```kotlin
dependencies {
  implementation(files("../sdk/lib/godark-0.2.0-all.jar"))
}
```

To consume the JAR from your own project outside this repo, either:

1. Copy `sdk/lib/godark-*-all.jar` into your project and point
   `implementation(files(...))` at it (the same way this repo does), or
2. Build it from the upstream source pinned in
   [`sdk/UPSTREAM_REF`](sdk/UPSTREAM_REF):

   ```bash
   git clone https://gitlab.prod-env.goquant.io/godark/gdx-java-sdk.git
   cd gdx-java-sdk
   git checkout <sha from sdk/UPSTREAM_REF>
   ./gradlew --no-daemon shadowJar
   # output: build/libs/godark-<version>-all.jar
   ```

Both paths use a single uber-JAR with all transitive dependencies shaded in;
no private Maven registry or repository configuration is required at the
consumer site.

## GodarkClient API

**Package:** `godark` (`GodarkClient` is a concrete class; construct with
`GodarkClient.builder()`.)

### Core lifecycle

| Method | Signature | Purpose |
|--------|-----------|---------|
| `connect` | `void connect() throws GodarkException` | Sign the key-pair WebSocket login and open the HPKE session |
| `disconnect` | `void disconnect()` | Close socket and reset session |
| `logout` | `void logout() throws GodarkException` | Logout then disconnect |
| `close` | `void close()` | `AutoCloseable` — delegates to `disconnect()` |
| `account` | `Optional<String> account()` | Authenticated base58 account after connect |

### Trading commands

| Method | Signature | Purpose |
|--------|-----------|---------|
| `placeOrder` | `OrderAck placeOrder(String symbol, String side, String orderType, String quantity, String price, String timeInForce, boolean aon, String minFillSize, Long expiryTime) throws GodarkException` | Place encrypted order (decimal strings) |
| `updateLeverage` | `OrderAck updateLeverage(String symbol, int leverage) throws GodarkException` | Set per-symbol account leverage (place/massQuote inherit this) |
| `cancelOrder` | `OrderAck cancelOrder(String orderId, String symbol) throws GodarkException` | Cancel by id (overload defaults symbol to `BTC-USDC-PERP`) |
| `modifyOrder` | `OrderAck modifyOrder(String orderId, String symbol, String newPrice, String newQuantity, String newTriggerPrice) throws GodarkException` | Modify price, quantity, and/or stop trigger (decimal strings) |
| `massQuote` | `MassQuoteAck massQuote(String symbol, List<MassQuoteLegInput> legs, Boolean postOnly) throws GodarkException` | Bulk cancel-replace ladder |

`side`, `orderType`, and `timeInForce` are **strings** at the command boundary
(for example `"SELL"`, `"LIMIT"`, `"GTC"`). Stream updates use protobuf enums on
the wire (see **Enums**).

WebSocket login signs the API key: `api_key`, timestamp, and an
Ed25519 signature over `{timestamp}GET/ws/v1`. `GodarkClient.connect()`
sends that frame. It does not mint a REST access token for the socket.

A client-order id is sealed inside the encrypted place. The sequencer owns the live `(account, client_order_id)` mapping. There is no `POST /orders/_register_coid`. Disconnect does not cancel resting orders.

- The id is 1-64 characters of `[A-Za-z0-9_-]`. Pass `null` to omit it. A blank or invalid value
  throws `IllegalArgumentException` before any send.
- A repeated live, filled, or cancelled id (24 h) returns the original order, not a second order.
  After an admission reject the id is free to reuse.
- A command timeout, a dropped connection, and REST HTTP 408 / 500 / 502 / 503 / 504 are an
  unknown outcome. With a client id the SDK then reads Get Order by that id:
  - a working or terminal row is the placed order (a `TRIGGERED` stop parent counts as placed;
    `triggeredOrderId` is the child);
  - a `REJECTED` row (order id `0`) throws `OrderRejectedException` with the catalog name;
  - `ORDER_NOT_FOUND` (2003) throws `PlaceUnconfirmedException` (safe to retry);
  - anything else throws `UnknownOutcomeException` (do not retry blindly).
  Without a client id an unknown outcome throws `UnknownOutcomeException`.
- `getOrderByClientOrderId` returns the row. `cancelOrderByClientId` cancels on that row's symbol
  and refuses a terminal row.
- `massQuote`, `batchModify`, and `batchCancel` throw `OrderRejectedException` on a whole-request
  reject.

### Streams

| Method | Signature | Purpose |
|--------|-----------|---------|
| `subscribe` | `void subscribe(String... channels) throws GodarkException` | Subscribe on `/ws/v1`. Accepted channels: `orders`, `positions`, `volume`, `open_interest`, `funding_rate`. An unknown channel fails immediately. No trades feed and no L2 book on `/ws/v1`. |
| `subscribe` | `void subscribe() throws GodarkException` | Subscribe to `orders` and `positions` |
| `unsubscribe` | `void unsubscribe(String... channels) throws GodarkException` | Unsubscribe |
| `pollOrderUpdate` | `Optional<OrderUpdate> pollOrderUpdate(long millis) throws InterruptedException` | Blocking poll from order queue |
| `pollPositionUpdate` | `Optional<PositionUpdate> pollPositionUpdate(long millis) throws InterruptedException` | Blocking poll from position queue |

Additional `poll*` methods exist for every other sequencer push type (see
**Callbacks**).

### Callbacks

```java
client.onOrderUpdate(u -> { });
client.onPositionUpdate(u -> { });
client.onReconnect(() -> { });
client.onError(e -> { });
```

Each `on*` registrar appends a listener; multiple subscribers are allowed.

Sequencer pushes beyond orders and positions use the same pattern — each has an
`on*` registrar **and** a matching `poll*` method on a bounded queue:

```java
client.onPositionsSnapshot(s -> { });
client.onSystemHealth(h -> { });
client.onBalanceUpdate(b -> { });
client.onMarginAlert(a -> { });
client.onFundingRateUpdate(f -> { });
client.onSettlementUpdate(s -> { });
```

| Push | Field highlights | Typical use |
|------|------------------|-------------|
| `PositionsSnapshot` | `rows()` (`PositionRow` with `symbolId`, `side`, `size`, `entryPrice`, `markPrice`, …), `source`, `serverTimestamp` | Hydrate open positions on connect; periodic refresh |
| `SystemHealthUpdate` | `componentId`, `state`, `serving`, `cause`, `updatedAtNanos`, `sequence`, `schemaVersion` | Component health |
| `BalanceUpdate` | `shieldedBalanceRaw` | Wallet / equity after fills or settlement |
| `MarginAlert` | `owner`, `symbolId`, `tier`, `marginRatioBps`, `markPrice`, `liquidationPrice`, `recovered` | Margin banner per owner and symbol |
| `FundingRateUpdate` | `symbolId`, `fundingRate`, `lastFundingRate`, `timestamp` | Funding ticker / metadata |
| `SettlementUpdate` | `batchId`, `status`, `txSignature`, `affectedUserUuids` | Batch reconciliation |

Each stream uses a single bounded queue per type (default capacity from
`GodarkClient.Builder.streamBufferSize`, typically **256**). When a queue is
full, the oldest entry may be dropped so the client stays live; both the
matching callback and `poll*` observe the same items.

### Concurrency rule

Only one encrypted command (`placeOrder`, `cancelOrder`, `modifyOrder`) should
be in flight at a time. Complete each call (or handle its exception) before
issuing the next. Push streams above may be consumed concurrently from
independent threads — that's the intended pattern in `FullTraderExample`.

## Core Types

**Package:** `godark` — value records in `godark.Types`.

Wire decimals are often exposed as **strings** on push types to preserve
sequencer precision. **Command APIs accept decimal strings only** for prices
and sizes (`placeOrder`, `modifyOrder`, mass-quote / batch-modify legs,
`PlaceOrderOptions` trigger/TP/SL/`quoteNotional`, min-fill). Pass literals
such as quantity `"0.001"` and price `"67500.5"`. The SDK normalizes those
strings with `Decimals.normalizeDecimal` against each instrument's
`price_decimals` / `quantity_decimals`.

### OrderAck

- `orderId` (`String`)
- `success` (`boolean`)
- `sequence` (`String`)
- `errorCode` (`String`, nullable) — symbolic code such as
  `"PRICE_DEVIATION_TOO_LARGE"` or `"MARGIN_INSUFFICIENT"`
- `error` (`String`, nullable) — human-readable message

### OrderUpdate

Record fields include `orderId`, `symbolId`, `side`, `status`, `updateType`,
`price`, `quantity`, `filledQty`, `remainingQty`, `cumFill`, `cancelReason`,
`rejectReason`, `correlationId`, `timestamp`, `avgFillPrice`, `tradingFee`,
and `realizedPnl`. Stringly-typed decimals preserve precision; status/lifecycle
fields use the protobuf enums under `gdx.common.v1.Types`.

`price` is the submitted limit price (the working limit on the order).
`avgFillPrice` is the execution VWAP: the running volume-weighted average
fill price. `avgFillPrice`, `tradingFee`, and `realizedPnl` are null when
the sequencer omits them, including `avgFillPrice` before any fill. A
positive `tradingFee` is a fee paid. A negative `tradingFee` is a maker
rebate. Print the decimal strings as received.

### AccountSummaryUpdate

`GodarkRestClient.getAccount()` and the plaintext WebSocket `account_update` return
`Types.AccountSummaryUpdate`: `account`, `serverTimestamp`, `asOfTx`, and `summary`
(`Types.AccountSummary`). The summary fields are decimal strings: `cashBalance`,
`unrealizedPnl`, `equity`, `positionMargin`, `orderMargin`, `initialMargin`,
`maintenanceMargin`, `available`, `withdrawable`, `pendingWithdrawals`, and `realizedPnl`.
`summary` is null when the venue does not know the totals yet. Do not read null as zero.

### PositionUpdate

Per-fill delta. Use this stream to drive incremental P&L / position accounting
between `PositionsSnapshot` refreshes.

Record fields include `account`, `symbolId`, `side`, `updateType`, `size`,
`entryPrice`, `previousSize`, `fillPrice`, `fillQty`, `correlationId`,
`timestamp`.

### PositionRow / PositionsSnapshot

`PositionsSnapshot` is the periodic / event-triggered authoritative view of
all open positions for the authenticated user. `rows()` holds one
`PositionRow` per `(symbolId, side)` pair, each with `size`, `entryPrice`,
`leverage`, and (when fresh) `markPrice` / `unrealizedPnl` / `notional`.
The snapshot also carries a `source` (`INITIAL` / `PERIODIC` / `EVENT`) and
the `serverTimestamp`.

### Other push payloads

| Type | Notable accessors |
|------|-------------------|
| `Types.SystemHealthUpdate` | `componentId`, `state`, `serving`, `cause`, `updatedAtNanos`, `sequence`, `schemaVersion` |
| `Types.BalanceUpdate` | `account`, `shieldedBalanceRaw`, `timestamp` |
| `Types.MarginAlert` | `owner`, `symbolId`, `tier`, `marginRatioBps`, `markPrice`, `liquidationPrice`, `stateVersion`, `recovered`, `ts` |
| `Types.FundingRateUpdate` | `symbolId`, `fundingRate`, `lastFundingRate`, `timestamp` |
| `Types.SettlementUpdate` | `batchId`, `status` (`SettlementBatchStatus`), `txSignature`, `timestamp`, `affectedUserUuids` |

## Enums

Protobuf enums used on streams and acks live under **`gdx.common.v1.Types`**
inside the JAR (for example `Side`, `OrderStatus`, `OrderUpdateType`,
`PositionUpdateType`, `CancelReason`, `PositionsSnapshotSource`,
`SettlementBatchStatus`). Command parameters still use **string** labels as
in **Trading commands**.

Commonly used wire values include:

- **Side:** `BUY`, `SELL`
- **Order types (wire / compatibility):** includes `MARKET`, `LIMIT`, and
  additional pegged types the sequencer understands
- **Time in force:** `GTC`, `IOC`, `FOK`, `GTD`
- **Order status / update types:** `NEW`, `FILLED`, `CANCELLED`, `REJECTED`,
  `MODIFIED`, … (see generated enum definitions in the JAR)

Note: the wire enum includes additional order types for compatibility, but
the bundled samples place post-only **`LIMIT`** orders only.

`Types.PlaceOrderOptions` (optional last argument on `placeOrder`) includes
`reduceOnly`, `postOnly`, `stpMode`, `pegOffsetBps`, `triggerPrice`,
`takeProfitPrice`, `stopLossPrice`, `slippageBps`, and `quoteNotional`.
`triggerPrice` / `takeProfitPrice` / `stopLossPrice` / `quoteNotional` are
**decimal strings** (not numbers). `slippageBps` is only for `MARKET` and
`STOP_MARKET`. Omit it (null) to use the venue max walk cap (localnet 5%);
typical explicit values are 50–500 bps (0.5%–5%). A `PEG` order is not
post-only (`postOnly` stays false; peg offset is `pegOffsetBps`).
`MassQuoteLegInput` and `BatchModifyLegInput` likewise take string prices/sizes
only.

## Errors

### GodarkException variants

Checked failures extend **`godark.GodarkException`** (and runtime problems may
still surface through `onError`):

- `AuthenticationException` — auth or handshake failure
- `SessionException` — HPKE setup handshake or encryption session errors
- `OrderRejectedException` — order rejected by the edge; use `errorCode()` for
  symbolic reasons
- `ConnectionException` — transport-level disconnect or failure
- `EncryptionException` — payload crypto errors
- `CommandTimeoutException` — command or auth exceeded transport timeouts

The `OrderRejectedException` variant is the one application code typically
branches on:

```java
try {
  Types.OrderAck ack = client.placeOrder(...);
  if (!ack.success()) {
    System.err.println("rejected: " + ack.error() + " (code=" + ack.errorCode() + ")");
  }
} catch (godark.OrderRejectedException ore) {
  System.err.println("rejected: " + ore.getMessage() + " (code=" + ore.errorCode() + ")");
}
```

### Order error codes

The sequencer's numeric ack codes are mapped to symbolic strings (e.g.
`PRICE_DEVIATION_TOO_LARGE`, `MARGIN_INSUFFICIENT`,
`SELF_TRADE_PREVENTION`) by the **`godark.OrderErrors`** lookup table:

| Symbol | Purpose |
|--------|---------|
| `OrderErrors.find(int code)` | Numeric ack code → `OrderErrors.Entry` |
| `OrderErrors.findSymbolic(String symbolic)` | Reverse lookup by symbolic name |
| `OrderErrors.Entry` | `{ code, symbolic, description }` |

The `OrderAck.errorCode()` and `OrderRejectedException.errorCode()` accessors
already return the symbolic string, so most callers won't need the lookup
directly — it's primarily there for debugging and for renderers that want to
surface the long-form description alongside the symbolic name.

See the bundled `Quickstart.java` / `FullTraderExample.java` sources for the
end-to-end try/catch / `onError` pattern.

## Example files in this distribution

| File | Gradle task | Purpose |
|------|-------------|---------|
| `examples/src/main/java/exchange/godark/examples/Quickstart.java` | `./gradlew runQuickstart` | Minimal connect, place, cancel |
| `examples/src/main/java/exchange/godark/examples/FullTraderExample.java` | `./gradlew runFullTraderExample` | Reference flow: callbacks, place / modify / cancel, mass-quote / batch-cancel |
| `examples/src/main/java/exchange/godark/examples/RestClientExample.java` | `./gradlew runRestClientExample` | REST auth, account reads, and public market-data GETs (not a REST trader) |
| `examples/src/main/java/exchange/godark/examples/support/Dotenv.java` | (helper) | Multi-path `.env` loader used by both example mains |

## Gradle integration (your own bot)

Add the vendored uber-JAR to your Gradle module (path is relative to that
module's `build.gradle.kts`; adjust if the JAR lives elsewhere):

```kotlin
dependencies {
  implementation(files("sdk/lib/godark-0.2.0-all.jar"))
}
```

Match the filename under `sdk/lib/` to the version shipped in this bundle (see
`sdk/UPSTREAM_REF` and the JAR name on disk).

## Standalone bot (`java` / `javac`)

Compile and run without Gradle: put `godark-*-all.jar` on the classpath together
with your compiled classes.

```bash
javac --release 17 -cp 'sdk/lib/*' -d out src/MyBot.java
GODARK_API_KEY_ID=gdk_... GODARK_PRIVATE_KEY_PATH=/path/to/key.pem java -cp "out:sdk/lib/*" com.example.MyBot
```

Minimal bot (same flow as the bundled quickstart: connect, far limit sell,
cancel). **Verified** against the public `GodarkClient` API and the vendored
JAR in this distribution:

```java
import godark.GodarkClient;
import godark.GodarkException;
import godark.Types;
import java.util.Optional;

public class MyBot {

  public static void main(String[] args) throws GodarkException {
    String kid = System.getenv("GODARK_API_KEY_ID");
    // PEM text or a path to the PEM file.
    String key =
        Optional.ofNullable(System.getenv("GODARK_PRIVATE_KEY"))
            .orElse(System.getenv("GODARK_PRIVATE_KEY_PATH"));
    if (kid == null || kid.isBlank() || key == null || key.isBlank()) {
      System.err.println("Set GODARK_API_KEY_ID and GODARK_PRIVATE_KEY (or GODARK_PRIVATE_KEY_PATH)");
      System.exit(1);
      return;
    }
    String base =
        Optional.ofNullable(System.getenv("GODARK_EDGE_URL"))
            .filter(s -> !s.isBlank())
            .orElse("wss://api.godark-dex.com");

    try (GodarkClient client =
        GodarkClient.builder().baseUrl(base).apiKeyId(kid).privateKey(key).build()) {
      client.connect();
      Types.OrderAck ack =
          client.placeOrder(
              "BTC-USDC-PERP",
              "SELL",
              "LIMIT",
              "0.01",
              "999999",
              "GTC",
              false,
              null,
              null);
      client.cancelOrder(ack.orderId(), "BTC-USDC-PERP");
    }
  }
}
```

Use `try-with-resources` so `close()` / `disconnect()` runs even if `connect()`
or trading throws. Handle `GodarkException` in production (log, backoff, or
surface `OrderRejectedException#errorCode()`).

## Vendored layout (`sdk/`)

The `godark` SDK is vendored as a fat JAR under `sdk/`:

```text
sdk/
├── UPSTREAM_REF              # exact upstream commit SHA the JAR was built from
├── lib/
│   └── godark-0.2.0-all.jar  # shaded uber-JAR (no private Maven registry needed)
└── shared/
    └── symbols.json          # canonical perp symbol table snapshot
```

The uber-JAR contains both the **public `godark.*` API** (`GodarkClient`,
`Types`, `Enums`, `*Exception`, `OrderErrors`, …) and the protobuf-generated
`gdx.common.v1.*`, `gdx.edge.v1.*`, `gdx.sequencer.v1.*` types under their
own packages. Transitive runtime dependencies (`io.netty.*`,
`com.fasterxml.jackson.*`, `com.google.*`, …) are shaded in; the JAR is
self-contained.

## Refreshing the vendored JAR

Maintainers refresh `sdk/` from a sibling `gdx-java-sdk` checkout:

```bash
./scripts/refresh_sdk.sh /path/to/gdx-java-sdk
```

The script:

1. Refuses to run if the upstream worktree is dirty (so the recorded SHA
   matches reality).
2. Runs `./gradlew --no-daemon shadowJar` in the upstream checkout to
   rebuild the shadow JAR.
3. Copies the produced `build/libs/godark-*-all.jar` into `sdk/lib/`,
   replacing any older variant.
4. Refreshes `sdk/shared/symbols.json` from upstream.
5. Writes the upstream HEAD SHA into `sdk/UPSTREAM_REF`.

After running it, `scripts/package.sh` performs a parity check — it rebuilds
the JAR a second time at the pinned SHA and confirms the vendored copy has
the same content as the freshly-built one. Layer 2 automation
(`auto-bump-sdk-pin.yml`) wraps this loop into a rolling auto-PR triggered by
SDK pushes.

## REST client example

`RestClientExample` demonstrates REST auth, account snapshots, positions,
open-order reads, and public funding/OI/volume GETs. `GodarkRestClient` also
supports encrypted place/get/modify/cancel, batch operations, mass quote, and
`updateLeverage`. Current core intentionally has no REST leverage read:
consume authenticated WebSocket leverage-settings pushes when that state is
required.
