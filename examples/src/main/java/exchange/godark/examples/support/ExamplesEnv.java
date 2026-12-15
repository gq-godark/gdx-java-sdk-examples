package exchange.godark.examples.support;

import godark.Environment;
import godark.GodarkClient;
import java.util.Arrays;

/**
 * Thin helpers for examples: {@link Dotenv} prefers the OS environment, then {@code .env} /
 * {@code .env.example}. Pass {@code GODARK_*} then {@code GDX_*} so the canonical name wins.
 */
public final class ExamplesEnv {

  public static final String TESTNET_HPKE_PIN =
      "ebd6646795900d8db2fe30a8f990476aef82a0967b312e556f79e955bc778f20";

  private static volatile String cachedAccount;

  private ExamplesEnv() {}

  public static String first(String... keys) {
    return Dotenv.getFirst(keys);
  }

  /**
   * Ed25519 PKCS#8 PEM text or a PEM file path. The SDK {@code privateKey(...)} builder reads a
   * value without {@code BEGIN} as a path.
   */
  public static String privateKey() {
    return first(
        "GODARK_PRIVATE_KEY", "GDX_PRIVATE_KEY", "GODARK_PRIVATE_KEY_PATH", "GDX_PRIVATE_KEY_PATH");
  }

  public static String firstOrDefault(String defaultValue, String... keys) {
    return Dotenv.getFirstOrDefault(defaultValue, keys);
  }

  public static boolean truthy(String... keys) {
    return Dotenv.truthy(keys);
  }

  public static boolean hasFlag(String[] args, String flag) {
    return Arrays.asList(args).contains(flag);
  }

  /** {@code ws://host/ws/v1} → {@code http://host} for HTTP probes. */
  public static String httpOriginFromWs(String wsBase) {
    String u = wsBase.strip().replaceAll("/+$", "");
    if (u.startsWith("wss://")) {
      return "https://" + u.substring(6);
    }
    if (u.startsWith("ws://")) {
      return "http://" + u.substring(5);
    }
    return u;
  }

  public static String hpkePinFor(String url) {
    String explicit = first("GODARK_HPKE_STATIC_PUBLIC_KEY", "GDX_HPKE_STATIC_PUBLIC_KEY");
    if (explicit != null && !explicit.isBlank()) {
      return explicit;
    }
    String lower = url == null ? "" : url.toLowerCase();
    if (lower.contains("devnet") || lower.contains("127.0.0.1") || lower.contains("localhost")) {
      return null;
    }
    return TESTNET_HPKE_PIN;
  }

  /** Resolve GODARK_ACCOUNT / GDX_ACCOUNT, or discover via a quick WebSocket login. */
  public static String resolveAccount(String baseOrRestUrl) throws Exception {
    String configured = first("GODARK_ACCOUNT", "GDX_ACCOUNT");
    if (configured != null && !configured.isBlank()) {
      return configured;
    }
    if (cachedAccount != null && !cachedAccount.isBlank()) {
      return cachedAccount;
    }
    String target =
        baseOrRestUrl != null && !baseOrRestUrl.isBlank()
            ? baseOrRestUrl
            : Environment.TESTNET.edgeBaseUrl();
    String lower = target.toLowerCase();
    if (lower.contains("127.0.0.1") || lower.contains("localhost")) {
      return "4uQeVj5tqViQh7yWWGStvkEG1Zmhx6uasJtWCJziofM";
    }
    String apiKeyId = first("GODARK_API_KEY_ID", "GDX_API_KEY_ID");
    String pk = privateKey();
    if (apiKeyId == null || apiKeyId.isBlank() || pk == null || pk.isBlank()) {
      return null;
    }
    String wsUrl =
        target.startsWith("https://")
            ? "wss://" + target.substring(8)
            : target.startsWith("http://") ? "ws://" + target.substring(7) : target;
    GodarkClient.Builder wb =
        GodarkClient.builder()
            .environment(Environment.TESTNET)
            .baseUrl(wsUrl)
            .apiKeyId(apiKeyId)
            .privateKey(pk);
    String pin = hpkePinFor(target);
    if (pin != null && !pin.isBlank()) {
      wb.hpkeStaticPublicKeyHex(pin);
    }
    GodarkClient ws = wb.build();
    try {
      ws.connect();
      String acct = ws.account().orElse(null);
      if (acct != null && !acct.isBlank()) {
        cachedAccount = acct;
      }
      return acct;
    } finally {
      try {
        ws.disconnect();
      } catch (Exception ignored) {
      }
    }
  }
}
