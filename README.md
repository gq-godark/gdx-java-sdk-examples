# GoDark Java Examples (Darkpool MM distribution)

This repository is a market-maker-facing distribution for GoDark's Java SDK.
It includes:

- a vendored **`godark-*-all.jar`** uber-JAR plus the upstream commit pin under
  `sdk/UPSTREAM_REF` — **no private Maven registry required**, the same idea
  as shipping the **`godark` wheel** in the Python MM bundle or **`libgodark.a`**
  in the C++ MM bundle
- minimal darkpool trading examples (post-only **limit** orders in the samples)
- a simple **`.env`** workflow (no shell `export` required)

The JAR is a *shaded* build: every transitive dependency
(`io.netty.*`, `com.fasterxml.jackson.*`, `com.google.*`, …) is rolled in,
so no third-party Maven registry lookup is needed at consumer-side build
time — only the **`godark`** package itself comes entirely from this repo.

## Prerequisites

| Item | Requirement |
|------|-------------|
| JDK | **17+** (Temurin or your distro's OpenJDK) |
| OS | Linux x86_64 recommended (matches published release ZIPs) |

Example on Debian/Ubuntu — install JDK 17 once:

```bash
sudo apt-get update
sudo apt-get install -y openjdk-17-jdk zip unzip
```

You need a vendored uber-JAR at `sdk/lib/godark-*-all.jar`. If it is missing
after a fresh clone, run `bash scripts/refresh_sdk.sh /path/to/gdx-java-sdk`
once (see [Refreshing `sdk/`](#refreshing-sdk-internal)). Release ZIPs already
include `sdk/lib/`.

## Testnet onboarding

Before running the examples, complete this setup flow:

1. Open the testnet frontend: `https://app.godark-dex.com`
2. Create an account using email sign-up.
3. Fund your testnet account using the faucet: `https://faucet.godark-dex.com`
4. In the frontend, go to **Settings → API Key Management** and click **Create API Key**.
5. Save the key ID and the Ed25519 private key (PKCS#8 PEM) for your local `.env`.

## Configure credentials

Copy the template and fill in your API credentials:

```bash
cp examples/.env.example examples/.env
```

Required:

- `GODARK_API_KEY_ID` — `gdk_` plus 32 hex digits.
- `GODARK_PRIVATE_KEY_PATH` (path to the PEM file), or `GODARK_PRIVATE_KEY` with the PEM on one
  line and literal `\n` escapes. A `.env` line cannot hold a multi-line PEM. There is no
  passphrase.

Optional:

- `GODARK_EDGE_URL` — override the edge URL (default: public testnet `wss://api.godark-dex.com` via the SDK Testnet environment preset).
- `GDX_HPKE_STATIC_PUBLIC_KEY` — sequencer HPKE static public key (64 hex). Required for **localnet/custom** encrypted trading; hosted testnet/devnet pins are baked in. Aliases: `GDX_HPKE_STATIC_PUBKEY`, `GODARK_HPKE_STATIC_PUBLIC_KEY`, `VITE_GDX_HPKE_STATIC_PUBKEY`.
- `GODARK_ACCOUNT` — base58 L2 account for encrypted REST. The edge does not return one. Localnet: `4uQeVj5tqViQh7yWWGStvkEG1Zmhx6uasJtWCJziofM`.
- `GODARK_TLS_SKIP_VERIFY` — set to `1` / `true` for dev TLS on `wss://`.

Legacy `GDX_*` names are accepted when the matching `GODARK_*` key is unset.

## Localnet (`gdx up`)

```bash
GODARK_EDGE_URL=ws://127.0.0.1:13300
GODARK_REST_URL=http://127.0.0.1:13300
GODARK_API_KEY_ID=gdk_...
GODARK_PRIVATE_KEY_PATH=/path/to/key.pem
GODARK_ACCOUNT=4uQeVj5tqViQh7yWWGStvkEG1Zmhx6uasJtWCJziofM
GDX_HPKE_STATIC_PUBLIC_KEY=1d61f116451fdfda1aa4aaf50b7200c3b362d0445bfa2d7ef1f80b3b8881a533
```

On localnet, `POST http://127.0.0.1:13304/internal/dev/api-keys` (header
`x-internal-key`, body `{"accounts":[...]}`) returns
`{keys:[{account, key_id, private_key}]}`; `private_key` is the PEM. Samples trade
`BTC-USDC-PERP` (tick 0.5, lot 0.0001) and snap prices to the 0.5 tick.

Protected REST is Ed25519-signed (`API-Key`, `API-Timestamp`, and `API-Signature`). There is no `POST /api/v1/auth/token`. Copy `VITE_GDX_HPKE_STATIC_PUBKEY` from `gdx-web/.env.localnet` if your pin differs. WebSocket login signs `GET /ws/v1`.

## Install

### From a released ZIP (recommended for MMs)

Download the latest **`gdx-java-sdk-*.zip`** from
[GitLab Releases](https://gitlab.prod-env.goquant.io/godark/gdx-java-sdk-examples/-/releases)
and unzip it. The bundle contains the prebuilt `godark-*-all.jar`, the Gradle
example project, and `.env.example` at the bundle root.

```bash
unzip gdx-java-sdk-*.zip
cd gdx-java-sdk-*/
cp .env.example .env
# fill in GODARK_API_KEY_ID and GODARK_PRIVATE_KEY_PATH (or GODARK_PRIVATE_KEY)

cd examples
chmod +x gradlew    # if needed
./gradlew --no-daemon runQuickstart
./gradlew --no-daemon runFullTraderExample
./gradlew --no-daemon runRestClientExample
```

The Gradle wrapper handles its own bootstrap (no system Gradle required) and
the bundled JAR is referenced from the project via `implementation(files(...))`,
so no Maven repository configuration is needed.

### From a git clone (development)

Credentials must live under `examples/` (Gradle’s working directory). The root
`.env.example` is only a pointer — do not copy it.

```bash
git clone https://gitlab.prod-env.goquant.io/godark/gdx-java-sdk-examples.git
cd gdx-java-sdk-examples
cp examples/.env.example examples/.env
# fill in credentials

cd examples
./gradlew --no-daemon runQuickstart
./gradlew --no-daemon runFullTraderExample
./gradlew --no-daemon runRestClientExample
```

List available tasks:

```bash
./gradlew tasks --group=examples
```

### In your own project (Maven or Gradle)

The SDK is also on the GoDark Maven repository. No token is necessary. The
repository serves the jar, the shaded `-all` jar, the sources, and the javadoc.
Coordinates: `exchange.godark:godark`.

Gradle (`build.gradle.kts`):

```kotlin
repositories {
    mavenCentral()
    maven { url = uri("https://gitlab.prod-env.goquant.io/api/v4/projects/8/packages/maven") }
}

dependencies {
    implementation("exchange.godark:godark:0.2.0")
}
```

Maven (`pom.xml`):

```xml
<repositories>
  <repository>
    <id>godark</id>
    <url>https://gitlab.prod-env.goquant.io/api/v4/projects/8/packages/maven</url>
  </repository>
</repositories>

<dependencies>
  <dependency>
    <groupId>exchange.godark</groupId>
    <artifactId>godark</artifactId>
    <version>0.2.0</version>
  </dependency>
</dependencies>
```

The registry version can be older than the jar in `sdk/lib/`. The examples in
this repository build against `sdk/lib/`. Available versions are in
`https://gitlab.prod-env.goquant.io/api/v4/projects/8/packages/maven/exchange/godark/godark/maven-metadata.xml`.

## Follow the current SDK

Pin: `sdk/UPSTREAM_REF`. Prices and sizes are **decimal strings**. Pass
literals at the call, for example quantity `"0.001"` and price `"67500.5"`.
Numeric constructors are gone. Do not convert a `double` before the call.

Environment **names** only (values stay in `.env`, never in this README):

| Name | Role |
|------|------|
| `GODARK_API_KEY_ID` | REST and WebSocket API key id |
| `GODARK_PRIVATE_KEY` | Ed25519 PKCS#8 PEM (one line with `\n` escapes in `.env`) |
| `GODARK_PRIVATE_KEY_PATH` | Path to the PEM file (instead of `GODARK_PRIVATE_KEY`) |
| `GODARK_EDGE_URL` | Optional edge origin (`GodarkClient` appends `/ws/v1`) |
| `GODARK_REST_URL` | Optional REST origin for `GodarkRestClient` |
| `GODARK_ACCOUNT` | Base58 account for encrypted REST. Localnet: `4uQeVj5tqViQh7yWWGStvkEG1Zmhx6uasJtWCJziofM` |
| `GDX_HPKE_STATIC_PUBLIC_KEY` | Required for localnet/custom HPKE |

**REST auth.** Each protected request is Ed25519-signed with the private key.
Headers are `API-Key` (`gdk_` + 32 hex), `API-Timestamp` (unix milliseconds),
and `API-Signature` (standard-base64 Ed25519). The message is
`{timestamp_ms}{METHOD}{path}{body}`, and
`path` includes the query (for example `/api/v1/orders`). Empty bodies sign as
empty bytes. The edge allows 5 seconds of clock skew. `GET /api/v1/time`,
`GET /api/v1/instruments`, and `GET /api/v1/rate-limits` stay unsigned.
`connect()` does not mint a token. Set `GODARK_ACCOUNT` for encrypted bodies;
localnet is `4uQeVj5tqViQh7yWWGStvkEG1Zmhx6uasJtWCJziofM`. See
`./gradlew runRestClientExample`.

**WebSocket login.** `GodarkClient.connect()` signs `{timestamp_ms}GET/ws/v1`
with the same Ed25519 key and sends `api_key`, `timestamp`, and `signature`.
The auth result includes `account`.

**Account.** `getAccount()` returns `Types.AccountSummaryUpdate`. Its `summary`
(`equity`, `available`, `withdrawable`, margins, PnL; decimal strings) is null
when the totals are not known yet.

**Subscribe.** On `/ws/v1` the channels are `orders`, `positions`, `volume`,
`open_interest`, and `funding_rate`. An unknown name fails the subscribe
immediately. There is no trades feed and no L2 book on `/ws/v1`.

```java
client.subscribe("orders", "positions");
```

**String place.** Quantity and price are strings. `slippageBps` applies only
to `MARKET` and `STOP_MARKET` (null omits the field; the venue uses its max
walk). A `PEG` order is not post-only.

```java
Types.OrderAck ack =
    client.placeOrder(
        "BTC-USDC-PERP", "SELL", "LIMIT", "0.01", "999999", "GTC", false, null, null);
```

A client-order id (1-64 characters of `[A-Za-z0-9_-]`) is sealed inside the encrypted place. The sequencer owns the live mapping. There is no `POST /orders/_register_coid`. When a place times out, drops, or gets REST HTTP 408 / 5xx, the SDK reads Get Order by that client id: a found row is the order, a `REJECTED` row throws `OrderRejectedException`, `ORDER_NOT_FOUND` throws `PlaceUnconfirmedException` (safe to retry), and anything else throws `UnknownOutcomeException`. Disconnect does not cancel resting orders. See `SDK_REFERENCE.md`.

**Read a position.** After `subscribe("positions")`, use
`onPositionsSnapshot` / `pollPositionsSnapshot` (`PositionRow.size` and
`entryPrice` are strings). `RestClientExample` reads positions, open orders,
and account over HTTP.

**Cancel.** `cancelOrder(orderId, symbol)` or `cancelAllOrders(symbol)`.

## Examples

| Sample | Gradle task | Purpose |
|--------|-------------|---------|
| `Quickstart.java` | `./gradlew runQuickstart` | Connect → subscribe `orders` + `positions` → post-only LIMIT sell priced from the live mark → cancel that order |
| `FullTraderExample.java` | `./gradlew runFullTraderExample` | Callbacks, post-only place / modify / cancel, mass-quote of its own orders |
| `RestClientExample.java` | `./gradlew runRestClientExample` | Ed25519-signed REST, positions / open orders / account reads, public funding / OI / volume |

The bundled samples place post-only **`LIMIT`** orders only.

## Packaging for market makers

Build a clean distributable ZIP from a sibling upstream checkout (the script
verifies the vendored JAR matches a fresh build at the recorded pin):

```bash
UPSTREAM_SRC=/path/to/gdx-java-sdk bash scripts/package.sh
```

The ZIP includes:

- `sdk/lib/godark-*-all.jar` — vendored uber-JAR (parity-checked against the
  pin at every release)
- `sdk/UPSTREAM_REF` — exact upstream `gdx-java-sdk` commit
- `sdk/shared/symbols.json` — symbol map snapshot
- `examples/` — Gradle project (`./gradlew runQuickstart`, …)
- `README.md`, `SDK_REFERENCE.md`, `.env.example`

Internal-only paths (`scripts/refresh_sdk.sh`, `scripts/package.sh`, `.git/`,
local `.env`, build artifacts) are **not** included.

CI publishes a tagged `gdx-java-sdk-*.zip` on every push to `main` via
`.github/workflows/release.yml`; download from
[GitLab Releases](https://gitlab.prod-env.goquant.io/godark/gdx-java-sdk-examples/-/releases).

## Layout

| Path | Purpose |
|------|---------|
| `examples/` | Gradle project (`./gradlew runQuickstart`, …) |
| `sdk/lib/` | Vendored `godark-*-all.jar` |
| `sdk/UPSTREAM_REF` | Pinned `gdx-java-sdk` git commit for the JAR |
| `sdk/shared/symbols.json` | Symbol map snapshot |
| `bundle/README.md` | Recipient-facing README packaged into the release ZIP |
| `bundle/SDK_REFERENCE.md` | Recipient-facing API reference packaged into the release ZIP |
| `SDK_REFERENCE.md` | Maintainer-grade API reference; mirrored in trimmed form at `bundle/SDK_REFERENCE.md` |
| `scripts/refresh_sdk.sh` | Rebuild `sdk/lib/` from a local `gdx-java-sdk` checkout + bump pin |
| `scripts/package.sh` | Assemble the release ZIP (parity-checked against the pin) |
| `.github/workflows/release.yml` | CI + GitHub Release on `main` |
| `.github/workflows/auto-bump-sdk-pin.yml` | Layer 2 listener that auto-PRs vendored-JAR refreshes when upstream `gdx-java-sdk` ships |

## Refreshing `sdk/` (internal)

From a clean `gdx-java-sdk` checkout at the commit you want to ship:

```bash
bash scripts/refresh_sdk.sh /path/to/gdx-java-sdk
git add sdk/
git commit -m "refresh: sync vendored jar with upstream"
```

The Layer 2 listener (`auto-bump-sdk-pin.yml`) wraps this loop into a rolling
auto-PR triggered by `gdx-java-sdk` pushes to `main`.
