package News;

import java.util.Map;

// 기사 분석하는 쪽. 기사 글만 읽고, 종목별로 긍정/부정 점수(-1.0 ~ +1.0)를 돌려줌.
// 지금은 단어장 방식(KeywordSentimentAnalyzer)이고, 나중에 AI 분석 등으로 바꾸고 싶으면 이걸 새로 구현하면 됨.
public interface SentimentAnalyzer {
    // 반환: 종목 코드 -> 점수. +1 에 가까울수록 호재, -1 에 가까울수록 악재. 영향 없는 종목은 포함하지 않음.
    Map<String, Double> analyze(String title, String body, StockCatalog catalog);
}
