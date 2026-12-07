package News;

import java.util.Map;
import java.util.Set;

// 그래프에 전송할 수치 수정하는 용도.
public final class PriceChange {
    private final String headline;      // 어느 기사 때문인지 (기사 제목)
    private final StockImpact impact;   // 변동률 쳌, (아이템 효과까지 반영된 값)
    private final boolean earnings;     // 실적 발표로 인한 변동이면 true (뉴스면 false)
    private final long timestampMillis; // 전달되는 시간 확인

    public PriceChange(String headline, StockImpact impact, long timestampMillis) {
        this(headline, impact, timestampMillis, false);
    }

    public PriceChange(String headline, StockImpact impact, long timestampMillis, boolean earnings) {
        this.earnings = earnings;
        if (impact == null) {
            throw new IllegalArgumentException("수치가 없는 뉴스입니다: " + headline);
        }
        this.headline = headline;
        this.impact = impact;
        this.timestampMillis = timestampMillis;
    }

    public String getHeadline() { return headline; }
    public boolean isEarnings() { return earnings; }
    public long getTimestampMillis() { return timestampMillis; }

    // 영향받는 종목 코드
    public Set<String> getStockCodes() { return impact.getStockCodes(); }

    //종목 코드 -> 변동률% 
    public Map<String, Double> getChanges() { return impact.getChangePercents(); }

    // 한 종목의 변동률(%). 영향 없는 종목이면 0으로 처리함. 없으면 0이라서 귀찮으면 걍 모든 종목에 박아넣어도 상관없음.
    public double getChangePercent(String stockCode) { return impact.getChangePercent(stockCode); }

    @Override
    public String toString() {
        return "PriceChange[" + headline + " " + impact + "]";
    }
}
