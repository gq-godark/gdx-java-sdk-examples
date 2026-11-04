package exchange.godark.examples;

import exchange.godark.examples.support.ExamplesEnv;
import exchange.godark.examples.support.LiveMark;
import exchange.godark.examples.support.TradeSafety;
import godark.GodarkException;
import godark.GodarkRestClient;
import godark.Types;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * REST trader: encrypted mass quote, modify, and cancel. Both limits are post-only and at least
 * 500 away from the live mark. The process cancels only the orders it places.
 *
 * <pre>
 *   ./gradlew -p examples runFullTraderRest
 * </pre>
 */
public final class FullTraderRest {

  private static final String SYMBOL = "BTC-USDC-PERP";

  private FullTraderRest() {}

  public static void main(String[] args) throws Exception {
    String apiKeyId = ExamplesEnv.first("GODARK_API_KEY_ID", "GDX_API_KEY_ID");
    String privateKey = ExamplesEnv.privateKey();
    if (apiKeyId == null || apiKeyId.isBlank() || privateKey == null || privateKey.isBlank()) {
      System.err.println(
          "Missing credentials: set GODARK_API_KEY_ID and GODARK_PRIVATE_KEY "
              + "(or GODARK_PRIVATE_KEY_PATH).");
      System.exit(1);
      return;
    }

    String restBase =
        ExamplesEnv.first("GODARK_REST_URL", "GDX_REST_URL", "GODARK_EDGE_URL", "GDX_EDGE_URL");
    String httpBase =
        restBase != null && !restBase.isBlank() ? LiveMark.httpOrigin(restBase) : null;
    GodarkRestClient.Builder builder =
        GodarkRestClient.builder().apiKeyId(apiKeyId).privateKey(privateKey);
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

    BigDecimal mark = LiveMark.resolve(httpBase == null ? "" : httpBase);
    String buy = TradeSafety.postOnlyBuy(mark, BigDecimal.ZERO);
    String buyModify = TradeSafety.postOnlyBuy(mark, new BigDecimal("100"));
    String sell = TradeSafety.postOnlySell(mark);
    System.out.printf("mark=%s buy=%s sell=%s qty=%s%n", mark.toPlainString(), buy, sell, LiveMark.QTY);

    List<String> own = new ArrayList<>();
    try (GodarkRestClient client = builder.build()) {
      client.connect();
      System.out.printf("identity account=%s%n", client.account().orElse("?"));
      Types.OpenOrdersSnapshot before = client.getOpenOrders();
      System.out.printf("open orders before: %d%n", TradeSafety.orderIds(before).size());

      Types.MassQuoteAck quote =
          client.massQuote(
              SYMBOL,
              List.of(
                  new Types.MassQuoteLegInput("BUY", buy, LiveMark.QTY),
                  new Types.MassQuoteLegInput("SELL", sell, LiveMark.QTY)),
              Boolean.TRUE);
      if (!quote.success() || quote.results() == null) {
        throw new IllegalStateException("mass quote rejected");
      }
      for (Types.MassQuoteLegResult leg : quote.results()) {
        if (leg.newOrderId() != null && !leg.newOrderId().isBlank()) {
          own.add(leg.newOrderId());
        }
        System.out.printf(
            "leg %d status=%s order=%s%n", leg.legIndex(), leg.status(), leg.newOrderId());
      }
      if (own.isEmpty()) {
        throw new IllegalStateException("mass quote returned no order ids");
      }

      Thread.sleep(1200);
      Types.OrderAck modified = client.modifyOrder(own.get(0), SYMBOL, buyModify, null);
      if (!modified.success()) {
        cancelOwn(client, own);
        throw new IllegalStateException("modify rejected for " + own.get(0));
      }
      System.out.printf("modified %s @ %s%n", own.get(0), buyModify);

      Thread.sleep(1200);
      cancelOwn(client, own);

      Types.OpenOrdersSnapshot after = client.getOpenOrders();
      TradeSafety.assertOwnOrdersFlat(TradeSafety.orderIds(after), own);
      for (Types.PositionRow row : client.getPositions().rows()) {
        if (row.symbolId() == LiveMark.BTC_SYMBOL_ID && !TradeSafety.sizeIsZero(row.size())) {
          throw new IllegalStateException("position still open size=" + row.size());
        }
      }
      System.out.println("flat");
    } catch (GodarkException e) {
      System.err.println(e.getMessage());
      System.exit(1);
    }
  }

  private static void cancelOwn(GodarkRestClient client, List<String> own) throws Exception {
    for (String id : own) {
      Types.OrderAck ack = client.cancelOrder(id, SYMBOL);
      System.out.printf("cancelled %s success=%s%n", id, ack.success());
      if (!ack.success()) {
        throw new IllegalStateException("cancel rejected for " + id);
      }
    }
  }
}
