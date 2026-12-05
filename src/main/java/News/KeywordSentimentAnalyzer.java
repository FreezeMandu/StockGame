package News;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

// 단어장 방식 분석기.
// 1) 기사를 문장 -> 절(쉼표, "반면", "지만" 등에서 끊음)로 나눔
// 2) 절마다 어떤 종목 이야기인지 찾음 (회사 이름 > 업종 이름 > 증시 전체 > 앞 절과 같은 대상)
// 3) 절의 긍정/부정 단어를 세서 그 종목에 쌓음 (회사/업종을 직접 말한 것과 시장 전체 이야기는 따로 쌓음)
// 4) 종목마다 (긍정 - 부정) / (긍정 + 부정) 비율에, 표현이 얼마나 많고 강한지를 곱해서 점수를 냄
//    시장 전체 이야기와 그 종목을 직접 말한 내용이 서로 반대면 직접 말한 내용을 따름.
//    ("증시는 약세지만 금융권은 강세" 면 금융 종목은 호재로 봄)
public final class KeywordSentimentAnalyzer implements SentimentAnalyzer {
    private static final double MASS = 8.0;       // 긍정/부정 표현이 이만큼 모이면 최대 강도 (작을수록 변동이 커짐)
    private static final double MIN_SCORE = 0.05; // 이보다 작은 점수는 영향 없는 것으로 봄

    private static final Pattern SENTENCE = Pattern.compile("[.!?…\\n]+");
    private static final Pattern CLAUSE = Pattern.compile("[,，、]|하지만|지만|반면|한편|그러나|다만");

    // "전자" + "업계" 처럼 업종 이름 뒤에 붙으면 그 업종 전체 이야기라고 봄
    private static final String[] SECTOR_SUFFIX = {"업계", "업종", "산업", "분야", "관련주", "섹터", "권"};
    // 이런 말이 있으면 시장 전체 이야기라고 봄
    private static final String[] MARKET_WORDS = {"증시", "시장전반", "시장전체", "전업종", "모든업종", "전종목"};

    @Override
    public Map<String, Double> analyze(String title, String body, StockCatalog catalog) {
        Map<String, double[]> sums = new LinkedHashMap<>(); // 종목 코드 -> {직접 긍정, 직접 부정, 시장전체 긍정, 시장전체 부정}
        Targets previous = new Targets(new LinkedHashSet<>(), false); // 바로 앞 절의 대상

        for (String sentence : SENTENCE.split(title + "\n" + body)) {
            for (String clause : CLAUSE.split(sentence)) {
                String text = normalize(clause);
                if (text.isEmpty()) continue;

                Targets targets = findTargets(text, catalog);
                if (targets.stocks.isEmpty()) {
                    targets = previous; // 대상이 안 나오면 앞 절과 같은 이야기로 봄 ("주가도 급등세다" 등)
                } else {
                    previous = targets;
                }

                double[] pn = SentimentLexicon.score(text);
                if (pn[0] + pn[1] == 0) continue;
                int offset = targets.market ? 2 : 0;
                for (StockInfo s : targets.stocks) {
                    double[] sum = sums.computeIfAbsent(s.getCode(), k -> new double[4]);
                    sum[offset] += pn[0];
                    sum[offset + 1] += pn[1];
                }
            }
        }

        Map<String, Double> scores = new LinkedHashMap<>();
        for (Map.Entry<String, double[]> e : sums.entrySet()) {
            double[] v = e.getValue();
            double pos, neg;
            boolean hasSpecific = v[0] + v[1] > 0, hasMarket = v[2] + v[3] > 0;
            if (hasSpecific && hasMarket && (v[0] - v[1]) * (v[2] - v[3]) < 0) {
                pos = v[0]; neg = v[1];                // 직접 말한 내용과 시장 전체 이야기가 반대면 직접 말한 내용만
            } else {
                pos = v[0] + v[2]; neg = v[1] + v[3];  // 아니면 둘 다 합침 (같은 방향이면 더 강하게)
            }
            double total = pos + neg;
            if (total == 0) continue;
            double ratio = (pos - neg) / total;            // 긍정 - 부정 비율 (-1 ~ +1)
            double strength = Math.min(1.0, total / MASS); // 표현이 많고 강할수록 1 에 가까움
            double score = ratio * strength;
            if (Math.abs(score) >= MIN_SCORE) scores.put(e.getKey(), score);
        }
        return scores;
    }

    // 띄어쓰기를 지우고 소문자로. ("칠성 전자" 와 "칠성전자" 를 같게 보려고)
    private static String normalize(String s) {
        return s.replaceAll("\\s+", "").replace("\"", "").replace("'", "").toLowerCase(Locale.ROOT);
    }

    // 어떤 종목 이야기인지 (market 이 true 면 시장 전체 이야기)
    private static final class Targets {
        final Set<StockInfo> stocks;
        final boolean market;
        Targets(Set<StockInfo> stocks, boolean market) { this.stocks = stocks; this.market = market; }
    }

    // 이 절이 어떤 종목 이야기인지
    private static Targets findTargets(String text, StockCatalog catalog) {
        Set<StockInfo> targets = new LinkedHashSet<>();

        // 1) 회사 이름이 직접 나옴
        for (StockInfo s : catalog.getAll()) {
            if (text.contains(normalize(s.getName()))) { targets.add(s); continue; }
            for (String alias : s.getAliases()) {
                if (text.contains(normalize(alias))) { targets.add(s); break; }
            }
        }
        if (!targets.isEmpty()) return new Targets(targets, false);

        // 2) 업종 이름이 나옴 ("전자업계", "금융권")
        for (String tag : catalog.allTags()) {
            String t = normalize(tag);
            for (String suffix : SECTOR_SUFFIX) {
                if (text.contains(t + suffix)) { targets.addAll(catalog.byTag(tag)); break; }
            }
        }
        if (!targets.isEmpty()) return new Targets(targets, false);

        // 3) 시장 전체 이야기
        for (String w : MARKET_WORDS) {
            if (text.contains(w)) { targets.addAll(catalog.getAll()); break; }
        }
        return new Targets(targets, true);
    }
}
