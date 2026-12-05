package News;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

// 기사 분석용 단어장. 띄어쓰기를 지운 글에서 단어가 있는지 찾아서 긍정/부정 점수를 매김.
// 단어 추가는 아래 문자열에 "단어=점수" 를 적으면 됨. (긍정은 +, 부정은 -, 숫자가 클수록 강함)
// 긴 단어(표현)부터 먼저 찾기 때문에 "대규모리콜" 을 넣어 두면 "리콜" 이 또 세어지지 않음.
final class SentimentLexicon {

    // 긍정 표현
    private static final String POSITIVE =
            "대성공=1.5, 사상최대=1.5, 역대최대=1.5, 역대최고=1.5, 사상최고=1.5, 신기록=1.5, 폭발적=1.5, 돌풍=1.5, 극찬=1.5, "
          + "대박=1.5, 쾌거=1.5, 폭등=1.5, 급증=1.5, 호황=1.5, 인기폭발=1.5, 급성장=1.5, 최대실적=1.5, 압도적=1.5, 흑자전환=1.5, "
          + "성공=1, 호조=1, 호재=1, 흥행=1, 성장=1, 개선=1, 흑자=1, 상승=1, 강세=1, 돌파=1, 수혜=1, 기대=1, 호평=1, 인기=1, "
          + "수주=1, 승인=1, 체결=1, 회복=1, 반등=1, 선전=1, 약진=1, 혁신=1, 호실적=1, 순항=1, 안정=1, 낙관=1, 훈풍=1, 완판=1, "
          + "급등=1, 증가=1, 확대=1, 늘어=1, 늘었=1, 늘고=1, 늘리=1, 투자유치=1, 우려해소=1, 우려불식=1, 논란해소=1, 의혹해소=1, "
          + "규제철회=1, 규제완화=1, 최고=1, 활기=1, 반색=1, 환영=1, 호응=1, 성과=1, 달성=1, 반사이익=1, "
          + "지원책=0.7, 유입=0.7, 매수세=0.7, 선두=0.7, 신뢰=0.7, 선정=0.5, 합의=0.5";

    // 부정 표현
    private static final String NEGATIVE =
            "폭락=-1.5, 급락=-1.5, 최악=-1.5, 쇼크=-1.5, 참사=-1.5, 파산=-1.5, 사상최저=-1.5, 곤두박질=-1.5, 대규모리콜=-1.5, "
          + "대형사고=-1.5, 추락=-1.5, 붕괴=-1.5, 대혼란=-1.5, 유가급등=-1.5, 물가급등=-1.5, 적자전환=-1.5, 적자확대=-1.5, "
          + "기대에못미=-1.5, 기대이하=-1, "
          + "부진=-1, 하락=-1, 감소=-1, 악화=-1, 적자=-1, 손실=-1, 논란=-1, 우려=-1, 사고=-1, 리콜=-1, 규제=-1, 소송=-1, "
          + "파업=-1, 중단=-1, 위기=-1, 유출=-1, 지연=-1, 차질=-1, 불만=-1, 실망=-1, 부담=-1, 약세=-1, 하향=-1, 둔화=-1, "
          + "불안정=-1, 불안=-1, 혼란=-1, 피해=-1, 제재=-1, 수사=-1, 의혹=-1, 결함=-1, 취소=-1, 무산=-1, 불발=-1, 반발=-1, "
          + "위축=-1, 축소=-1, 이탈=-1, 부실=-1, 과징금=-1, 타격=-1, 탈락=-1, "
          + "연체율상승=-1, 연체증가=-1, 비용증가=-1, 비용상승=-1, 원가상승=-1, 원가부담=-1, 손실증가=-1, 부담확대=-1, "
          + "피해확대=-1, 우려확대=-1, 불안확대=-1, 논란확산=-1, 의혹확산=-1, 피해확산=-1, "
          + "금리인상=-0.7, 대피=-0.7, 당혹=-0.7, 연체=-0.7, 매도세=-0.7, 소동=-0.5";

    // 강조하는 말 (그 절의 점수를 키움) / 약하게 하는 말 (점수를 줄임)
    private static final String INTENSIFIERS = "크게, 대폭, 매우, 역대급, 급격히, 엄청, 연일, 잇따라, 대거, 일제히";
    private static final String DAMPENERS = "소폭, 다소, 약간, 일부, 제한적, 일시적, 잠시, 미미, 조금";

    // 부정하는 말: 이게 있으면 "성공하지 못했다" 처럼 뜻이 뒤집힌 걸로 봄
    private static final String[] NEGATIONS = {"못했", "못한", "못하", "않았", "않는", "않고", "않을", "없었", "없다", "없는"};

    private static final double INTENSIFY = 1.4;
    private static final double DAMPEN = 0.5;
    private static final double NEGATION_WEIGHT = 0.8;

    private static final class Entry {
        final String word;
        final double weight;
        final int kind; // 0 = 긍정/부정 표현, 1 = 강조, 2 = 약화
        Entry(String word, double weight, int kind) { this.word = word; this.weight = weight; this.kind = kind; }
    }

    private static final List<Entry> ENTRIES = new ArrayList<>();
    static {
        parse(POSITIVE, 0);
        parse(NEGATIVE, 0);
        for (String w : INTENSIFIERS.split(",")) ENTRIES.add(new Entry(w.trim(), 0, 1));
        for (String w : DAMPENERS.split(",")) ENTRIES.add(new Entry(w.trim(), 0, 2));
        // 긴 표현부터 찾도록 정렬
        ENTRIES.sort(Comparator.comparingInt((Entry e) -> e.word.length()).reversed());
    }

    private SentimentLexicon() {}

    private static void parse(String table, int kind) {
        for (String item : table.split(",")) {
            String[] kv = item.trim().split("=");
            ENTRIES.add(new Entry(kv[0].trim(), Double.parseDouble(kv[1].trim()), kind));
        }
    }

    // 한 절(띄어쓰기 지운 글)의 {긍정 점수, 부정 점수} 를 돌려줌. 둘 다 0 이상.
    static double[] score(String text) {
        boolean[] used = new boolean[text.length()]; // 이미 센 글자 (같은 글자를 두 번 세지 않으려고)
        double pos = 0, neg = 0;
        boolean intensify = false, dampen = false;

        for (Entry e : ENTRIES) {
            int from = 0;
            while ((from = text.indexOf(e.word, from)) >= 0) {
                int to = from + e.word.length();
                if (isFree(used, from, to)) {
                    for (int i = from; i < to; i++) used[i] = true;
                    if (e.kind == 1) intensify = true;
                    else if (e.kind == 2) dampen = true;
                    else if (e.weight > 0) pos += e.weight;
                    else neg += -e.weight;
                    from = to;
                } else {
                    from++;
                }
            }
        }

        double factor = 1.0;
        if (intensify) factor *= INTENSIFY;
        if (dampen) factor *= DAMPEN;
        pos *= factor;
        neg *= factor;

        // 긍정만 있거나 부정만 있는데 "못했다/않았다" 같은 부정하는 말이 있으면 뜻을 뒤집음
        if ((pos > 0) != (neg > 0) && hasNegation(text)) {
            double tmp = pos;
            pos = neg * NEGATION_WEIGHT;
            neg = tmp * NEGATION_WEIGHT;
        }
        return new double[] {pos, neg};
    }

    private static boolean isFree(boolean[] used, int from, int to) {
        for (int i = from; i < to; i++) if (used[i]) return false;
        return true;
    }

    private static boolean hasNegation(String text) {
        for (String n : NEGATIONS) if (text.contains(n)) return true;
        return false;
    }
}
