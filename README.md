# GoDark Java Examples (Darkpool MM distribution)

> **Latest Releases (`2026-12-15` — `v0.2.0-devnet` & `v0.2.0-testnet`):** For **GoDark DevNet** (`https://app.devnet.godark-dex.com`), clone `-b v0.2.0-devnet` or download the standalone `.zip` from [`v0.2.0-devnet`](https://github.com/gq-godark/gdx-java-sdk-examples/releases/tag/v0.2.0-devnet). For **GoDark TestNet** (`https://app.godark-dex.com`), clone `-b v0.2.0-testnet` or download from [`v0.2.0-testnet`](https://github.com/gq-godark/gdx-java-sdk-examples/releases/tag/v0.2.0-testnet). See [`CHANGELOG.md`](./CHANGELOG.md) for release notes.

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
5. Use the generated key ID and secret for your local `.env`.

## Configure credentials

Copy the template and fill in your API credentials:

```bash
cp examples/.env.example examples/.env
```

Required:

- `GODARK_API_KEY_ID`
- `GODARK_API_SECRET`
- `GODARK_PASSPHRASE` — required for API key-pair auth.

Optional:

- `GODARK_EDGE_URL` — override the edge URL (default: public testnet `wss://api.godark-dex.com` via the SDK Testnet environment preset).
- `GDX_HPKE_STATIC_PUBLIC_KEY` — sequencer HPKE static public key (64 hex). Required for **localnet/custom** encrypted trading; hosted testnet/devnet pins are baked in. Aliases: `GDX_HPKE_STATIC_PUBKEY`, `GODARK_HPKE_STATIC_PUBLIC_KEY`, `VITE_GDX_HPKE_STATIC_PUBKEY`.
- `GODARK_ACCOUNT` — optional base58 fallback for custom edges that omit `account` from auth.
- `GODARK_TLS_SKIP_VERIFY` — set to `1` / `true` for dev TLS on `wss://`.

Legacy `GDX_*` names are accepted when the matching `GODARK_*` key is unset.

## Localnet (`gdx up`)

```bash
GODARK_EDGE_URL=ws://127.0.0.1:13300
GODARK_API_KEY=test-key-1
GDX_HPKE_STATIC_PUBLIC_KEY=1d61f116451fdfda1aa4aaf50b7200c3b362d0445bfa2d7ef1f80b3b8881a533
gdx fund 00000000-0000-4000-8000-000000000001
```

Copy `VITE_GDX_HPKE_STATIC_PUBKEY` from `gdx-web/.env.localnet` if your pin differs.

## Install

### From a released ZIP (recommended for MMs)

Download the latest **`gdx-java-sdk-*.zip`** from
[GitHub Releases](https://github.com/gq-godark/gdx-java-sdk-examples/releases)
and unzip it. The bundle contains the prebuilt `godark-*-all.jar`, the Gradle
example project, and `.env.example` at the bundle root.

```bash
unzip gdx-java-sdk-*.zip
cd gdx-java-sdk-*/
cp .env.example .env
# fill in GODARK_API_KEY_ID, GODARK_API_SECRET, GODARK_PASSPHRASE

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
git clone https://github.com/gq-godark/gdx-java-sdk-examples.git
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

## Follow the current SDK

Pin: `sdk/UPSTREAM_REF`. Prices and sizes are **decimal strings**. Pass
literals at the call, for example quantity `"0.001"` and price `"67500.5"`.
Numeric constructors are gone. Do not convert a `double` before the call.

Environment **names** only (values stay in `.env`, never in this README):

| Name | Role |
|------|------|
| `GODARK_API_KEY_ID` | REST and WebSocket key-pair id |
| `GODARK_API_SECRET` | Key-pair secret |
| `GODARK_PASSPHRASE` | Key-pair passphrase |
| `GODARK_EDGE_URL` | Optional edge origin (`GodarkClient` appends `/ws/v1`) |
| `GODARK_REST_URL` | Optional REST origin for `GodarkRestClient` |
| `GODARK_ACCOUNT` | Optional base58 fallback when auth omits `account` |
| `GDX_HPKE_STATIC_PUBLIC_KEY` | Required for localnet/custom HPKE |

**REST auth.** `GodarkRestClient.connect()` posts `client_credentials` to
`POST /api/v1/auth/token` and keeps the returned `access_token`. See
`./gradlew runRestClientExample`.

**WebSocket login.** `GodarkClient.connect()` does not send
`id:secret:passphrase` on the socket. For a key pair it mints that same REST
access token (`AccessToken.mintAccessToken`) and passes the token to the
WebSocket `authenticate` frame. A legacy opaque `GODARK_API_KEY` is sent as
the token itself.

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

A non-blank client-order id is registered only after a **successful WebSocket**
place: `POST /orders/_register_coid` runs with the place correlation, and the
local map is written only after HTTP 200. REST `placeOrder` refuses a
client-order id; it does not register one.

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
| `RestClientExample.java` | `./gradlew runRestClientExample` | REST token auth, positions / open orders / account reads, public funding / OI / volume |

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
[GitHub Releases](https://github.com/gq-godark/gdx-java-sdk-examples/releases).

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
