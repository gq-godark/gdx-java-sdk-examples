# GoDark Java SDK Examples

> **Latest Releases (`v0.2.0-devnet` & `v0.2.0-testnet` — 2026-12-15):** `main` tracks upcoming `0.3.0` staging. To integrate against live GoDark environments today, clone `-b v0.2.0-devnet` (DevNet) or `-b v0.2.0-testnet` (TestNet), or download the pre-packaged `.zip` bundles from [**GitHub Releases**](https://github.com/gq-godark/gdx-java-sdk-examples/releases). See [`CHANGELOG.md`](./CHANGELOG.md) for release notes and DevNet reset policy.

Official GoDark Java SDK (`exchange.godark:godark`) and runnable dark-pool trading examples. The shaded uber-JAR (`sdk/lib/godark-0.2.0-all.jar`, bundling Netty, Jackson, and Protobuf) and Gradle wrapper (`examples/gradlew` / `examples/gradlew.bat`) ship directly in this repository — either download the self-contained [`godark-java-sdk-v0.2.0-testnet.zip`](https://github.com/gq-godark/gdx-java-sdk-examples/releases/tag/v0.2.0-testnet) release bundle or clone `-b v0.2.0-testnet` directly.

- **Requirements:** **JDK 17+** — JDK 17, 21, or newer (Linux, macOS, Windows; Gradle 8.10 wrapper included; compiles targeting `--release 17` bytecode cleanly on any JDK ≥ 17)

## Onboarding (TestNet)

1. Open the GoDark TestNet app: `https://app.godark-dex.com`
2. Sign up, fund your wallet via Circle's faucet at `https://faucet.circle.com` (select **Solana Devnet** for USDC, plus Solana Devnet SOL for network fees), and deposit USDC into your **Trading Balance** (collateral vault).
3. Go to **Settings → API Key Management → Create API Key** and save:
   - **API Key ID** (`gdk_...`)
   - **Ed25519 Private Key** (`PKCS#8 PEM`, displayed once)
4. Copy `examples/.env.example` to `examples/.env` and set `GODARK_API_KEY_ID` and `GODARK_PRIVATE_KEY_PATH` (or single-line `GODARK_PRIVATE_KEY`). `GODARK_EDGE_URL`, `GODARK_REST_URL`, and `GDX_HPKE_STATIC_PUBLIC_KEY` are already pre-configured for TestNet on `v0.2.0-testnet` (for DevNet `https://app.devnet.godark-dex.com`, clone `-b v0.2.0-devnet` instead).

## Install, build, and run

> **Pre-packaged Release `.zip` option:** Prefer a standalone archive without `git`? Download [`godark-java-sdk-v0.2.0-testnet.zip`](https://github.com/gq-godark/gdx-java-sdk-examples/releases/tag/v0.2.0-testnet), run `unzip godark-java-sdk-v0.2.0-testnet.zip && cd godark-java-sdk-v0.2.0-testnet`, copy `examples/.env.example` to `examples/.env`, and run `cd examples && ./gradlew --no-daemon build`.

*(Gradle runs with `examples/` as its working directory, so `.env` and any relative `GODARK_PRIVATE_KEY_PATH` live under `examples/`.)*

### 1. One-time OS and JDK 17 setup

- **Linux (Ubuntu / Debian):**
  ```bash
  sudo apt-get update && sudo apt-get install -y git openjdk-17-jdk
  java -version
  ```
- **macOS:** Symlink Homebrew's keg-only `openjdk@17` so `/usr/libexec/java_home` and Gradle discover it automatically:
  ```bash
  brew install git openjdk@17
  sudo ln -sfn "$(brew --prefix openjdk@17)/libexec/openjdk.jdk" /Library/Java/JavaVirtualMachines/openjdk-17.jdk
  /usr/libexec/java_home -v 17 && java -version
  ```
- **Windows (PowerShell):**
  ```powershell
  winget install --id Git.Git -e
  winget install --id EclipseAdoptium.Temurin.17.JDK -e
  # Open a new PowerShell window, then verify:
  java -version
  ```

### 2. Clone, configure `examples/.env`, build, and run

**Linux and macOS:**

```bash
git clone -b v0.2.0-testnet https://github.com/gq-godark/gdx-java-sdk-examples.git
cd gdx-java-sdk-examples
cp examples/.env.example examples/.env
# Save your Ed25519 private key to ./examples/godark-key.pem (chmod 600 examples/godark-key.pem), then set in examples/.env:
#   GODARK_API_KEY_ID=gdk_...
#   GODARK_PRIVATE_KEY_PATH=./godark-key.pem

cd examples
chmod +x gradlew
./gradlew --no-daemon build

./gradlew --no-daemon runQuickstart
./gradlew --no-daemon runFullTraderExample
./gradlew --no-daemon runRestClientExample
```

**Windows (PowerShell):**

```powershell
git clone -b v0.2.0-testnet https://github.com/gq-godark/gdx-java-sdk-examples.git
cd gdx-java-sdk-examples
Copy-Item examples\.env.example examples\.env
# Save your Ed25519 private key to .\examples\godark-key.pem, then set in examples\.env:
#   GODARK_API_KEY_ID=gdk_...
#   GODARK_PRIVATE_KEY_PATH=./godark-key.pem

cd examples
.\gradlew.bat --no-daemon build

.\gradlew.bat --no-daemon runQuickstart
.\gradlew.bat --no-daemon runFullTraderExample
.\gradlew.bat --no-daemon runRestClientExample
```

## Examples

| Gradle task | Source | Purpose |
| --- | --- | --- |
| `./gradlew runQuickstart` | `Quickstart.java` | Ed25519-signed WebSocket login → `subscribe("orders", "positions")` → post-only `LIMIT` sell priced off the live mark → cancel |
| `./gradlew runFullTraderExample` | `FullTraderExample.java` | Callbacks, post-only place / modify / cancel, mass quote / batch cancel |
| `./gradlew runRestClientExample` | `RestClientExample.java` | Ed25519-signed REST, encrypted account / position / open-order snapshots, public market reads |

## Bulk / Mass Quoting & Batch Orders

Both the WebSocket client and REST client natively support market-maker bulk operations (demonstrated in `full_trader_example` and `full_trader_rest`):

- **Mass Quote (`mass_quote` / `massQuote` / `MassQuote`):** Submit **1–20** two-sided `LIMIT` (`GTC` / `GTD`) legs on one symbol in a single encrypted batch; pass `cancel_order_id` (`cancelOrderId` / `CancelOrderID`) per leg on refresh ticks for atomic cancel-replace.
- **Batch Modify (`batch_modify` / `batchModify` / `BatchModify`):** Post-only bulk amend of **1–20** resting orders (quantity-only decreases preserve FIFO queue priority).
- **Batch Cancel (`batch_cancel` / `batchCancel` / `BatchCancel`) & Cancel All (`cancel_all_orders` / `cancelAllOrders` / `CancelAllOrders`):** Cancel **1–20** resting order IDs in one batch, or pull all resting orders for a symbol / account over WebSocket.

All prices and sizes on the trading API are **decimal strings** (`"0.001"`, `"67500.5"`). In the bundled examples, `GODARK_ACCOUNT` is resolved automatically via WebSocket login if omitted in `examples/.env`. See [`SDK_REFERENCE.md`](./SDK_REFERENCE.md) for the full client reference.
