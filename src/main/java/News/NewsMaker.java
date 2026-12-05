package News;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

// 뉴스 한 건을 처음부터 끝까지 만드는 곳.
// 기사 글 생성 -> 글을 읽고 분석(종목별 호재/악재 점수) -> 점수를 변동률(%)로 바꿈 -> 어울리는 이미지 고르기
public final class NewsMaker {
    private static final int MAX_TRIES = 8;           // 영향받는 종목이 하나도 없는 기사가 나오면 다시 만드는 최대 횟수
    private static final double JITTER_RANGE = 0.3;   // 종목마다 변동률에 0.85 ~ 1.15 배를 곱해서 조금씩 다르게 함
    private static final int MARKET_WIDE_COUNT = 8;   // 이 종목 수 이상이 영향받으면 "증시 전반" 기사로 봄

    private final ArticleGenerator generator;
    private final SentimentAnalyzer analyzer;
    private final StockCatalog catalog;
    private final NewsImageMaker images;
    private final double maxChangePercent;

    public NewsMaker(NewsConfig config, StockCatalog catalog, Random random) {
        this(new TemplateArticleGenerator(catalog, random), new KeywordSentimentAnalyzer(), catalog,
                new NewsImageMaker(config.getImageDirectory()), config.getMaxChangePercent());
    }

    // 생성기/분석기를 직접 골라서 만들 때 (나중에 다른 방식으로 바꿀 때 사용)
    NewsMaker(ArticleGenerator generator, SentimentAnalyzer analyzer, StockCatalog catalog,
              NewsImageMaker images, double maxChangePercent) {
        this.generator = generator;
        this.analyzer = analyzer;
        this.catalog = catalog;
        this.images = images;
        this.maxChangePercent = maxChangePercent;
        // 첫 기사가 늦게 나오지 않도록 글꼴/그림 준비를 미리 해 둠 (결과는 버림)
        try { images.make("준비", true, ""); } catch (RuntimeException ignored) { }
    }

    // positive 가 true 면 호재 기사, false 면 악재 기사를 만듦.
    public NewsArticle make(boolean positive, Random random) {
        GeneratedText text = null;
        for (int i = 0; i < MAX_TRIES; i++) {
            text = generator.generate(positive);
            Map<String, Double> scores = analyzer.analyze(text.getTitle(), text.getBody(), catalog);
            StockImpact impact = toImpact(scores, random);
            if (impact != null) {
                return new NewsArticle(text.getTitle(), text.getBody(), pickImage(impact), impact);
            }
        }
        // 계속 영향받는 종목이 없으면 수치 없는 기사로 그냥 보여줌
        return new NewsArticle(text.getTitle(), text.getBody(), null, null);
    }

    // 분석 점수(-1 ~ +1)를 변동률(%)로 바꿈. 영향받는 종목이 없으면 null
    private StockImpact toImpact(Map<String, Double> scores, Random random) {
        Map<String, Double> percents = new LinkedHashMap<>();
        for (Map.Entry<String, Double> e : scores.entrySet()) {
            double jitter = 1.0 - JITTER_RANGE / 2 + random.nextDouble() * JITTER_RANGE;
            double percent = e.getValue() * maxChangePercent * jitter;
            percent = Math.max(-maxChangePercent, Math.min(maxChangePercent, percent));
            percent = Math.round(percent * 10) / 10.0; // 소수 첫째 자리까지
            if (Math.abs(percent) >= 0.1) percents.put(e.getKey(), percent);
        }
        return percents.isEmpty() ? null : new StockImpact(percents);
    }

    // 가장 크게 영향받는 종목의 업종과 방향으로 이미지를 고름
    private BufferedImage pickImage(StockImpact impact) {
        List<Map.Entry<String, Double>> sorted = new ArrayList<>(impact.getChangePercents().entrySet());
        sorted.sort((a, b) -> Double.compare(Math.abs(b.getValue()), Math.abs(a.getValue())));

        StockInfo main = catalog.get(sorted.get(0).getKey());
        boolean up = sorted.get(0).getValue() >= 0;
        String label = sorted.size() >= MARKET_WIDE_COUNT || main == null ? "증시 전반" : main.getSector();

        StringBuilder names = new StringBuilder();
        for (int i = 0; i < Math.min(3, sorted.size()); i++) {
            StockInfo s = catalog.get(sorted.get(i).getKey());
            if (s == null) continue;
            if (names.length() > 0) names.append(" · ");
            names.append(s.getName());
        }
        return images.make(label, up, names.toString());
    }
}
