package News;

import java.util.Random;

//뉴스 묶는 클래스. 
public final class NewsEvent {
    private final String id;            // 폴더 이름
    private final NewsArticle opening;  // 첫 뉴스
    private final NewsArticle good;     // 호재 후속 뉴스 (단발성 뉴스면  null)
    private final NewsArticle bad;      // 악재 후속 뉴스 (단발성 뉴스면  null)
    private final double goodProbability; // 호재 나올 확률 계산. 1 = 100%로 계산

    public NewsEvent(String id, NewsArticle opening, NewsArticle good, NewsArticle bad, double goodProbability) {
        this.id = id;
        this.opening = opening;
        this.good = good;
        this.bad = bad;
        this.goodProbability = goodProbability;
    }

    public String getId() { return id; }
    public NewsArticle getOpening() { return opening; }

    // 기본 호재 확률 (아이템 효과 적용 전)
    public double getGoodProbability() { return goodProbability; }

    // 단발성인지 확인
    public boolean hasFollowUp() { return good != null && bad != null; }

    // 호재 악재 결정. 호재 확률은 아이템 효과까지 반영한 값을 넘겨받음.
    public NewsArticle pickFollowUp(Random random, double goodProbability) {
        if (!hasFollowUp()) {
            throw new IllegalStateException(id + " 는 후속 뉴스가 없는 뉴스입니다.");
        }
        return random.nextDouble() < goodProbability ? good : bad;
    }
}
