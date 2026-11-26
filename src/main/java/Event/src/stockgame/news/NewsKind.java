package Event.src.stockgame.news;

// 뉴스 종류
public enum NewsKind {
    STANDALONE,     // 단발성 뉴스
    INITIAL,        // 후속 있는 뉴스. 수치 전달 안함.
    FOLLOW_UP_GOOD, // 후속 호재 뉴스
    FOLLOW_UP_BAD   // 후속 악재 뉴스
}
