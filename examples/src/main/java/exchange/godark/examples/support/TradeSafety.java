package exchange.godark.examples.support;

import godark.Types;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Shared checks for the trader samples. Prices stay on the 0.5 tick and at least 500 away from
 * the mark. After cancel, the sample's own order ids must be gone.
 */
public final class TradeSafety {

  private TradeSafety() {}

  public static String postOnlySell(BigDecimal mark) {
    return LiveMark.sellPrice(mark);
  }

  public static String postOnlyBuy(BigDecimal mark, BigDecimal extraBelow) {
    return LiveMark.buyPrice(mark, extraBelow);
  }

  public static List<String> orderIds(Types.OpenOrdersSnapshot snapshot) {
    List<String> ids = new ArrayList<>();
    if (snapshot == null || snapshot.rows() == null) {
      return ids;
    }
    for (Types.OpenOrderRow row : snapshot.rows()) {
      if (row.orderId() != null && !row.orderId().isBlank()) {
        ids.add(row.orderId());
      }
    }
    return ids;
  }

  /** Throws when any id this sample created is still in the open-order snapshot. */
  public static void assertOwnOrdersFlat(List<String> openIds, List<String> ownIds) {
    for (String own : ownIds) {
      if (own == null || own.isBlank()) {
        continue;
      }
      if (openIds.contains(own)) {
        throw new IllegalStateException("order still open: " + own);
      }
    }
  }

  public static boolean sizeIsZero(String size) {
    if (size == null || size.isBlank()) {
      return true;
    }
    try {
      return new BigDecimal(size.strip()).signum() == 0;
    } catch (NumberFormatException e) {
      return false;
    }
  }
}
