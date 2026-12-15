# GoDark Java SDK Examples

Official GoDark Java SDK (`exchange.godark:godark`) and runnable dark-pool trading examples. The shaded uber-JAR (`sdk/lib/godark-0.2.0-all.jar`, bundling Netty, Jackson, and Protobuf) and Gradle wrapper (`examples/gradlew` / `examples/gradlew.bat`) ship directly in this repository — clone this tag and build with `./gradlew --no-daemon build` directly (do not download older unpinned archive builds from Releases).

- **Requirements:** **JDK 17** (Linux, macOS, Windows; Gradle 8.10 wrapper included)
- **JDK 17 toolchain note:** `examples/build.gradle.kts` targets `JavaLanguageVersion.of(17)`. Install JDK 17 specifically (if only JDK 21+ is installed without JDK 17, Gradle toolchain detection reports `Cannot find a Java installation matching {languageVersion=17}`).

## Onboarding (TestNet)

1. Open the GoDark TestNet app: `https://app.godark-dex.com`
2. Sign up, fund your wallet via `https://faucet.godark-dex.com`, and deposit USDC into your **Trading Wallet** (collateral vault).
3. Go to **Settings → API Key Management → Create API Key** and save:
   - **API Key ID** (`gdk_...`)
   - **Ed25519 Private Key** (`PKCS#8 PEM`, displayed once)
4. Copy `examples/.env.example` to `examples/.env` and set `GODARK_API_KEY_ID` and `GODARK_PRIVATE_KEY_PATH` (or single-line `GODARK_PRIVATE_KEY`). `GODARK_EDGE_URL`, `GODARK_REST_URL`, and `GDX_HPKE_STATIC_PUBLIC_KEY` are already pre-configured for TestNet on `v0.2.0-testnet` (for DevNet `https://app.devnet.godark-dex.com`, clone `-b v0.2.0-devnet` instead).

## Install, build, and run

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

All prices and sizes on the trading API are **decimal strings** (`"0.001"`, `"67500.5"`). In the bundled examples, `GODARK_ACCOUNT` is resolved automatically via WebSocket login if omitted in `examples/.env`. See [`SDK_REFERENCE.md`](./SDK_REFERENCE.md) for the full client reference.
