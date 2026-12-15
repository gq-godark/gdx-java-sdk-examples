# GoDark Java SDK

This package provides the GoDark Java SDK and minimal examples for encrypted
darkpool trading.

Bundled samples place post-only `LIMIT` orders priced from a live mark.

## Package contents

- `sdk/lib/` — `godark-*-all.jar`
- `sdk/shared/symbols.json` — symbol map snapshot
- `examples/` — Gradle project (`./gradlew runQuickstart`, `./gradlew runFullTraderExample`)
- `SDK_REFERENCE.md` — API reference
- `.env.example` — environment template at the bundle root (copy to `.env` here, or to `examples/.env` to override)

## 1) Prerequisites

- Linux x86_64 (or macOS / Windows with JDK 17+)
- **JDK 17+** (Temurin recommended)

```bash
sudo apt-get update
sudo apt-get install -y openjdk-17-jdk zip unzip
```

The Gradle wrapper (`./gradlew`) bootstraps Gradle for the examples project.

## 2) Create testnet credentials

1. Open the testnet frontend: `https://app.godark-dex.com`
2. Create an account using email sign-up.
3. Fund your testnet account using the faucet: `https://faucet.circle.com (Solana Devnet)`
4. In the frontend, go to **Settings → API Key Management** and click **Create API Key**.
5. Save the key ID and the Ed25519 private key (PKCS#8 PEM) for your local `.env`.

## 3) Configure environment

Copy the bundle-root `.env.example` to `.env` and set:

- `GODARK_API_KEY_ID`
- `GODARK_PRIVATE_KEY_PATH` (path to the PEM file), or `GODARK_PRIVATE_KEY` with the PEM on one
  line and literal `\n` escapes. A `.env` line cannot hold a multi-line PEM.

Hosted testnet needs only these credentials; localnet and custom edges also require `GDX_HPKE_STATIC_PUBLIC_KEY`.

Optional:

- `GODARK_EDGE_URL` — override the edge URL.
- `GDX_HPKE_STATIC_PUBLIC_KEY` — override the sequencer HPKE pin (**not required for testnet**). Aliases: `GDX_HPKE_STATIC_PUBKEY`, `GODARK_HPKE_STATIC_PUBLIC_KEY`, `VITE_GDX_HPKE_STATIC_PUBKEY`.

```bash
cp .env.example .env
# optional override when running from examples/: cp ../.env examples/.env
```

Also optional for custom edges: `GODARK_ACCOUNT` (base58 fallback), `GODARK_TLS_SKIP_VERIFY`.

## 4) Run quickstart

From the unzipped bundle root:

```bash
cd examples
chmod +x gradlew    # if needed (e.g. unzip from Windows lost the execute bit)
./gradlew --no-daemon runQuickstart
```

Or run the full trader example:

```bash
./gradlew --no-daemon runFullTraderExample
```

## Gradle integration (your own bot)

Add the JAR to your Gradle module (use the filename under `sdk/lib/`):

```kotlin
dependencies {
  implementation(files("sdk/lib/godark-0.2.0-all.jar"))
}
```

Then in `MyBot.java`:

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
    if (kid == null || key == null) {
      System.err.println("Set GODARK_API_KEY_ID and GODARK_PRIVATE_KEY (or GODARK_PRIVATE_KEY_PATH)");
      System.exit(1);
    }
    String base =
        Optional.ofNullable(System.getenv("GODARK_EDGE_URL"))
            .filter(s -> !s.isBlank())
            .orElse("wss://api.godark-dex.com");

    try (GodarkClient client =
        GodarkClient.builder()
            .baseUrl(base)
            .apiKeyId(kid)
            .privateKey(key)
            .build()) {
      client.connect();
      client.subscribe("orders", "positions");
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

See `SDK_REFERENCE.md` for the full client API.
