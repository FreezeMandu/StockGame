package News;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

// 문장 틀(ArticleTemplates)을 골라서 회사/업종 이름을 채워 넣어 기사를 만듦.
// 기사 유형: 회사 한 곳(40%), 같은 업종 경쟁사(15%), 업종 전체(25%), 시장 전체/여러 업종(20%)
public final class TemplateArticleGenerator implements ArticleGenerator {
    private final StockCatalog catalog;
    private final Random random;
    private final List<StockInfo[]> rivalPairs = new ArrayList<>(); // 같은 업종의 (A, B) 모든 짝

    public TemplateArticleGenerator(StockCatalog catalog, Random random) {
        this.catalog = catalog;
        this.random = random;
        for (String tag : catalog.allTags()) {
            List<StockInfo> group = catalog.byTag(tag);
            for (StockInfo a : group) {
                for (StockInfo b : group) {
                    if (a != b) rivalPairs.add(new StockInfo[] {a, b});
                }
            }
        }
    }

    @Override
    public GeneratedText generate(boolean positive) {
        int r = random.nextInt(100);
        if (r < 40) return company(positive);
        if (r < 55 && !rivalPairs.isEmpty()) return rival(positive);
        if (r < 80) return sector(positive);
        return macro(positive);
    }

    // 회사 한 곳 기사
    private GeneratedText company(boolean positive) {
        StockInfo stock = pick(catalog.getAll());
        String[][] table = positive ? ArticleTemplates.COMPANY_POSITIVE : ArticleTemplates.COMPANY_NEGATIVE;
        String[] row = pickRow(table, stock);

        Map<String, String> names = new HashMap<>();
        names.put("A", stock.getName());
        String body = Korean.fill(row[2], names) + " " + Korean.fill(row[3], names);
        if (random.nextInt(100) < 30) body += " " + reaction(positive); // 가끔 투자자 반응 한 줄 더

        Map<String, Integer> intended = new LinkedHashMap<>();
        intended.put(stock.getCode(), positive ? 1 : -1);
        return new GeneratedText(Korean.fill(row[1], names), body, intended);
    }

    // 같은 업종 경쟁사 기사 (한쪽은 호재, 다른 쪽은 악재)
    private GeneratedText rival(boolean positive) {
        StockInfo[] pair = rivalPairs.get(random.nextInt(rivalPairs.size()));
        String[][] table = positive ? ArticleTemplates.RIVAL_POSITIVE : ArticleTemplates.RIVAL_NEGATIVE;
        String[] row = table[random.nextInt(table.length)];

        Map<String, String> names = new HashMap<>();
        names.put("A", pair[0].getName());
        names.put("B", pair[1].getName());

        Map<String, Integer> intended = new LinkedHashMap<>();
        intended.put(pair[0].getCode(), positive ? 1 : -1);
        intended.put(pair[1].getCode(), positive ? -1 : 1);
        return new GeneratedText(Korean.fill(row[0], names), Korean.fill(row[1], names) + " " + Korean.fill(row[2], names), intended);
    }

    // 업종 전체 기사
    private GeneratedText sector(boolean positive) {
        List<String> tags = new ArrayList<>(catalog.allTags());
        String tag = tags.get(random.nextInt(tags.size()));
        String[][] table = positive ? ArticleTemplates.SECTOR_POSITIVE : ArticleTemplates.SECTOR_NEGATIVE;
        String[] row = table[random.nextInt(table.length)];

        Map<String, String> names = new HashMap<>();
        names.put("S", tag);
        String body = Korean.fill(row[1], names) + " " + reaction(positive);

        Map<String, Integer> intended = new LinkedHashMap<>();
        for (StockInfo s : catalog.byTag(tag)) intended.put(s.getCode(), positive ? 1 : -1);
        return new GeneratedText(Korean.fill(row[0], names), body, intended);
    }

    // 시장 전체/여러 업종 기사
    private GeneratedText macro(boolean positive) {
        String[][] table = positive ? ArticleTemplates.MACRO_POSITIVE : ArticleTemplates.MACRO_NEGATIVE;
        String[] row = table[random.nextInt(table.length)];
        return new GeneratedText(row[1], row[2] + " " + row[3], parseIntended(row[0]));
    }

    // "*:+;금융:-" 같은 설명을 종목별 방향으로 바꿈 (뒤에 나온 것이 앞의 것을 덮어씀)
    private Map<String, Integer> parseIntended(String spec) {
        Map<String, Integer> intended = new LinkedHashMap<>();
        for (String part : spec.split(";")) {
            String[] kv = part.split(":");
            int sign = kv[1].trim().equals("+") ? 1 : -1;
            List<StockInfo> group = kv[0].trim().equals("*") ? catalog.getAll() : catalog.byTag(kv[0].trim());
            for (StockInfo s : group) intended.put(s.getCode(), sign);
        }
        return intended;
    }

    // 이 회사에 어울리는 문장 틀 하나 고르기
    private String[] pickRow(String[][] table, StockInfo stock) {
        List<String[]> candidates = new ArrayList<>();
        for (String[] row : table) {
            if (row[0].equals("*")) { candidates.add(row); continue; }
            for (String tag : row[0].split(",")) {
                if (stock.getTags().contains(tag.trim())) { candidates.add(row); break; }
            }
        }
        return candidates.get(random.nextInt(candidates.size()));
    }

    private String reaction(boolean positive) {
        String[] pool = positive ? ArticleTemplates.REACTION_POSITIVE : ArticleTemplates.REACTION_NEGATIVE;
        return pool[random.nextInt(pool.length)];
    }

    private <T> T pick(List<T> list) { return list.get(random.nextInt(list.size())); }
}
