package News;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

// 실적 발표 한 번을 만드는 곳. 모든 회사의 실적을 한꺼번에 정해서 기사 한 건으로 정리함.
// 회사마다 서프라이즈 / 부합 / 쇼크 중 하나가 완전 랜덤으로 정해지고, 결과에 따라 변동률(%)이 달라짐.
// (뉴스와는 별개. 뉴스 기사 내용과 상관없음)
public final class EarningsMaker {
    private static final double P_SURPRISE = 0.30;  // 어닝 서프라이즈(예상보다 좋음) 확률
    private static final double P_SHOCK = 0.30;     // 어닝 쇼크(예상보다 나쁨) 확률. 나머지는 부합
    private static final double STRONG_MIN = 0.45;  // 서프라이즈/쇼크 변동 크기: 최대 변동률의 45% ~ 100%
    private static final double MEET_RANGE = 0.15;  // 부합 변동 크기: 최대 변동률의 -15% ~ +15% (거의 안 움직임)

    private static final String[] INTRO = {
        "주요 상장사들의 실적 발표가 한꺼번에 공개됐다.",
        "이번 실적 시즌의 성적표가 일제히 나왔다.",
        "상장사들이 최근 실적을 잇따라 내놨다."
    };

    // 회사별 문장 틀. {A} 자리에 회사 이름이 들어가고 조사는 자동으로 붙음. 새 문장은 여기에 한 줄 추가하면 됨.
    private static final String[] GOOD = {
        "{A:은} 시장 예상을 웃도는 호실적을 내놨다. 주가도 오를 것으로 예상된다.",
        "{A:은} 기대 이상의 성적표를 받았다. 투자자들의 관심이 커질 전망이다.",
        "{A:이} 깜짝 실적을 발표했다. 주가에 긍정적으로 작용할 것으로 보인다.",
        "{A:은} 예상보다 좋은 실적을 기록했다. 당분간 상승세가 이어질 것으로 전망된다."
    };
    private static final String[] OK = {
        "{A:은} 시장 예상에 부합하는 실적을 냈다. 주가는 크게 움직이지 않을 것으로 보인다.",
        "{A} 실적은 예상 수준이었다. 시장 반응은 잠잠할 것으로 전망된다.",
        "{A:은} 무난한 성적표를 내놨다. 주가에는 큰 영향이 없을 것으로 예상된다."
    };
    private static final String[] BAD = {
        "{A:은} 시장 예상에 못 미치는 실적을 냈다. 주가는 내릴 것으로 우려된다.",
        "{A:은} 기대에 못 미치는 성적표를 받았다. 투자 심리가 위축될 전망이다.",
        "{A:이} 실망스러운 실적을 발표했다. 주가에 부담으로 작용할 것으로 보인다.",
        "{A:은} 예상보다 부진한 실적을 기록했다. 당분간 약세가 이어질 수 있다는 관측이다."
    };

    private final StockCatalog catalog;
    private final NewsImageMaker images;
    private final double maxChangePercent;

    public EarningsMaker(NewsConfig config, StockCatalog catalog) {
        this(catalog, new NewsImageMaker(config.getImageDirectory()), config.getEarningsMaxChangePercent());
    }

    EarningsMaker(StockCatalog catalog, NewsImageMaker images, double maxChangePercent) {
        this.catalog = catalog;
        this.images = images;
        this.maxChangePercent = maxChangePercent;
    }

    // 모든 종목의 실적을 정해서 기사 한 건으로 만듦. impact 에는 모든 종목이 들어 있음. (기사 글에는 수치를 쓰지 않음)
    public NewsArticle make(Random random) {
        Map<String, Double> percents = new LinkedHashMap<>();
        List<String> good = new ArrayList<>(); // 기사에 쓸 문장들
        List<String> ok = new ArrayList<>();
        List<String> bad = new ArrayList<>();
        String best = null, worst = null; // 가장 좋았던 / 나빴던 회사 (제목용)
        double bestP = 0, worstP = 0, total = 0;
        // 같은 묶음 안에서 같은 문장이 반복되지 않게, 문장 틀을 섞어 두고 순서대로 하나씩 씀 (다 쓰면 다시 처음부터)
        List<String> goodPool = shuffled(GOOD, random), okPool = shuffled(OK, random), badPool = shuffled(BAD, random);

        for (StockInfo s : catalog.getAll()) {
            double r = random.nextDouble();
            double percent;
            if (r < P_SURPRISE) {
                percent = strong(random);
            } else if (r < P_SURPRISE + P_SHOCK) {
                percent = -strong(random);
            } else {
                percent = (random.nextDouble() * 2 - 1) * MEET_RANGE * maxChangePercent;
            }
            percent = Math.round(percent * 10) / 10.0; // 소수 첫째 자리까지
            percents.put(s.getCode(), percent);
            total += percent;

            Map<String, String> name = Map.of("A", s.getName());
            if (percent >= MEET_RANGE * maxChangePercent + 0.05) {
                good.add(Korean.fill(goodPool.get(good.size() % goodPool.size()), name));
                if (best == null || percent > bestP) { best = s.getName(); bestP = percent; }
            } else if (percent <= -(MEET_RANGE * maxChangePercent + 0.05)) {
                bad.add(Korean.fill(badPool.get(bad.size() % badPool.size()), name));
                if (worst == null || percent < worstP) { worst = s.getName(); worstP = percent; }
            } else {
                ok.add(Korean.fill(okPool.get(ok.size() % okPool.size()), name));
            }
        }

        StringBuilder body = new StringBuilder(INTRO[random.nextInt(INTRO.length)]);
        for (List<String> group : List.of(good, ok, bad)) {
            if (!group.isEmpty()) body.append("\n\n").append(String.join(" ", group));
        }

        boolean up = total >= 0;
        BufferedImage image = images.make("실적 발표", up, up ? "전체적으로 호조" : "전체적으로 부진");
        return new NewsArticle(title(best, worst), body.toString(), image, new StockImpact(percents), "실적 발표");
    }

    // 제목. 가장 좋았던/나빴던 회사를 내세움
    private static String title(String best, String worst) {
        if (best != null && worst != null) return "실적 발표…" + best + " 호실적, " + worst + " 부진";
        if (best != null) return "실적 발표…" + best + " 등 호실적 이어져";
        if (worst != null) return "실적 발표…" + worst + " 등 부진한 성적";
        return "실적 발표…대체로 예상 수준";
    }

    private static List<String> shuffled(String[] options, Random random) {
        List<String> list = new ArrayList<>(java.util.Arrays.asList(options));
        java.util.Collections.shuffle(list, random);
        return list;
    }

    private double strong(Random random) {
        return (STRONG_MIN + random.nextDouble() * (1 - STRONG_MIN)) * maxChangePercent;
    }
}
