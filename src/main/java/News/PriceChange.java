package News;

import java.util.Map;
import java.util.Set;

// 그래프에 전송할 수치 수정하는 용도.
public final class PriceChange {
    private final String eventId;       // 어느 뉴스 때문인지
    private final NewsKind kind;        // 뉴스 종류는 뭐지? (단발성 / 후속 여부 확인)
    private final StockImpact impact;   // 변동률 쳌,
    private final long timestampMillis; // 전달되는 시간 확인

    // impact 는 아이템 효과까지 반영된 변동률
    public PriceChange(NewsArticle article, StockImpact impact, long timestampMillis) {
        if (impact == null) {
            throw new IllegalArgumentException("수치가 없는 뉴스입니다: " + article);
        }
        this.eventId = article.getEventId();
        this.kind = article.getKind();
        this.impact = impact;
        this.timestampMillis = timestampMillis;
    }

    public String getEventId() { return eventId; }
    public NewsKind getKind() { return kind; }
    public long getTimestampMillis() { return timestampMillis; }

    // 영향받는 종목 코드
    public Set<String> getStockCodes() { return impact.getStockCodes(); }

    //종목 코드 -> 변동률% 
    public Map<String, Double> getChanges() { return impact.getChangePercents(); }

    // 한 종목의 변동률(%). 영향 없는 종목이면 0으로 처리함. 없으면 0이라서 귀찮으면 걍 모든 종목에 박아넣어도 상관없음.
    public double getChangePercent(String stockCode) { return impact.getChangePercent(stockCode); }

    @Override
    public String toString() {
        return "PriceChange[" + eventId + "/" + kind + " " + impact + "]";
    }
}
