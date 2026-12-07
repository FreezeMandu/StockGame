package Event.src.stockgame.news;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

// 종목 별 변동률 모아놓음
public final class StockImpact {
    private final Map<String, Double> changePercents; // 종목 코드 -> 변동률(%) 형태로 되어있음

    public StockImpact(Map<String, Double> changePercents) {
        if (changePercents == null || changePercents.isEmpty()) {
            throw new IllegalArgumentException("영향을 받는 종목이 최소 1개는 있어야 합니다.");
        }
        // 읽기 전용으로 보관함. 수정 불가능함.
        this.changePercents = Collections.unmodifiableMap(new LinkedHashMap<String, Double>(changePercents));
    }

    /** 종목 코드 -> 변동률(%) 전체 */
    public Map<String, Double> getChangePercents() { return changePercents; }

    /** 영향을 받는 종목 코드들 */
    public Set<String> getStockCodes() { return changePercents.keySet(); }

    /** 한 종목의 변동률(%). 영향 없는 종목이면 0 */
    public double getChangePercent(String stockCode) {
        Double v = changePercents.get(stockCode);
        return v == null ? 0.0 : v.doubleValue();
    }

    @Override
    public String toString() { return format(changePercents); }

    // 출력용 문자열 만들기 가능. 형태: {A=+8.00%, B=+5.50%}
    static String format(Map<String, Double> map) {
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, Double> e : map.entrySet()) {
            if (!first) sb.append(", ");
            sb.append(e.getKey()).append(String.format(Locale.ROOT, "=%+.2f%%", e.getValue()));
            first = false;
        }
        return sb.append("}").toString();
    }
}
