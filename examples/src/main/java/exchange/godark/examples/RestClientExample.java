package exchange.godark.examples;

import com.fasterxml.jackson.databind.JsonNode;
import exchange.godark.examples.support.ExamplesEnv;
import godark.GodarkRestClient;
import godark.Types;

/**
 * Minimal GodarkRestClient demo — public market-data GETs, Ed25519-signed REST, and account
 * snapshots.
 *
 * <p>For encrypted place/modify/cancel over REST, see the REST trader sample in the SDK.
 *
 * <pre>
 *   ./gradlew -p examples runRestClientExample
 * </pre>
 *
 * <p>Environment: GODARK_API_KEY_ID, GODARK_PRIVATE_KEY or GODARK_PRIVATE_KEY_PATH; GODARK_ACCOUNT for
 * encrypted reads (localnet defaults to 4uQeVj5tqViQh7yWWGStvkEG1Zmhx6uasJtWCJziofM); optional
 * GODARK_REST_URL.
 */
public final class RestClientExample {

  private RestClientExample() {}

  public static void main(String[] args) throws Exception {
    String apiKeyId = ExamplesEnv.first("GODARK_API_KEY_ID", "GDX_API_KEY_ID");
    String privateKey = ExamplesEnv.privateKey();
    if (apiKeyId == null
        || apiKeyId.isBlank()
        || privateKey == null
        || privateKey.isBlank()) {
      System.err.println(
          "Missing credentials: set GODARK_API_KEY_ID and GODARK_PRIVATE_KEY "
              + "(or GODARK_PRIVATE_KEY_PATH).");
      System.exit(1);
      return;
    }

    String restBase =
        ExamplesEnv.first(
            "GODARK_REST_URL", "GDX_REST_URL", "GODARK_EDGE_URL", "GDX_EDGE_URL");
    String httpBase =
        restBase != null && !restBase.isBlank()
            ? exchange.godark.examples.support.LiveMark.httpOrigin(restBase)
            : null;
    GodarkRestClient.Builder builder =
        GodarkRestClient.builder()
            .apiKeyId(apiKeyId)
            .privateKey(privateKey);
    String configuredAccount = ExamplesEnv.first("GODARK_ACCOUNT", "GDX_ACCOUNT");
    if (configuredAccount == null || configuredAccount.isBlank()) {
      String host = httpBase == null ? "" : httpBase.toLowerCase();
      if (host.contains("127.0.0.1") || host.contains("localhost")) {
        configuredAccount = "4uQeVj5tqViQh7yWWGStvkEG1Zmhx6uasJtWCJziofM";
      }
    }
    if (configuredAccount != null && !configuredAccount.isBlank()) {
      builder.account(configuredAccount);
    }
    if (httpBase != null) {
      builder.restBaseUrl(httpBase);
    }

    try (GodarkRestClient client = builder.build()) {
      JsonNode rates = client.getFundingRates();
      JsonNode oi = client.getOpenInterest();
      JsonNode vol = client.getVolume();
      System.out.printf("funding_rates: %d symbols%n", rates.size());
      System.out.printf("open_interest: %d symbols%n", oi.size());
      JsonNode syms = vol.get("symbols");
      int symCount = syms != null && syms.isArray() ? syms.size() : 0;
      System.out.printf(
          "volume: total_24h=%s symbols=%d%n", vol.path("total_volume_24h").asText("?"), symCount);

      System.out.println("connecting (Ed25519-signed REST)...");
      client.connect();
      System.out.printf("identity account=%s%n", client.account().orElse("?"));

      Types.PositionsSnapshot positions = client.getPositions();
      Types.OpenOrdersSnapshot open = client.getOpenOrders();
      Types.AccountSummaryUpdate account = client.getAccount();
      System.out.printf("positions: %d rows%n", positions.rows().size());
      System.out.printf("open_orders: %d rows%n", open.rows().size());
      Types.AccountSummary summary = account.summary();
      if (summary == null) {
        System.out.println("account summary unknown (not yet computed)");
      } else {
        System.out.printf(
            "account equity=%s available=%s withdrawable=%s as_of_tx=%d%n",
            summary.equity(), summary.available(), summary.withdrawable(), account.asOfTx());
      }

      System.out.println("REST reads succeeded.");
      System.out.println("For REST trading (place/modify/cancel), see the SDK REST trader.");
    } catch (Exception e) {
      System.err.println(e.getMessage());
      System.exit(1);
    }
  }
}
