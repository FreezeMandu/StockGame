package News;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

// 뉴스가 알고 있는 종목 목록. 반드시 Main.Main.createStocks() 의 종목(코드, 이름)과 맞춰야 함.
// 업종(tags)은 기사에 "전자업계", "금융권" 같은 말이 나왔을 때 어떤 종목들이 영향받는지 정하는 데 씀.
public final class StockCatalog {
    private final List<StockInfo> stocks;

    public StockCatalog(List<StockInfo> stocks) {
        this.stocks = List.copyOf(stocks);
    }

    // 지금 게임의 10개 종목. 종목이 바뀌거나 업종을 고치고 싶으면 여기만 수정하면 됨.
    public static StockCatalog defaultCatalog() {
        List<StockInfo> list = new ArrayList<>();
        //                    코드    이름           업종들(첫 번째가 대표)       기사에서 부르는 다른 이름
        list.add(new StockInfo("SS", "칠성 전자",    List.of("전자", "반도체"),    List.of("칠성전자", "칠성")));
        list.add(new StockInfo("KT", "KC 통신사",    List.of("통신", "IT"),        List.of("KC통신", "KC통신사")));
        list.add(new StockInfo("LG", "RG 전자제품",  List.of("가전", "전자"),      List.of("RG전자")));
        list.add(new StockInfo("NX", "낙슨",         List.of("게임", "IT"),        List.of()));
        list.add(new StockInfo("HD", "형대 자동차",  List.of("자동차"),            List.of("형대차")));
        list.add(new StockInfo("BS", "봉산은행",     List.of("은행", "금융"),      List.of()));
        list.add(new StockInfo("HH", "일화생명",     List.of("보험", "금융"),      List.of()));
        list.add(new StockInfo("CP", "쿠방",         List.of("유통", "IT"),        List.of()));
        list.add(new StockInfo("KK", "가가오톡",     List.of("플랫폼", "IT"),      List.of()));
        list.add(new StockInfo("NS", "눙심",         List.of("식품"),              List.of()));
        return new StockCatalog(list);
    }

    public List<StockInfo> getAll() { return stocks; }

    // 종목 코드로 종목 찾기. 없으면 null
    public StockInfo get(String code) {
        for (StockInfo s : stocks) {
            if (s.getCode().equals(code)) return s;
        }
        return null;
    }

    // 업종 이름으로 종목 찾기 (예: "금융" -> 봉산은행, 일화생명)
    public List<StockInfo> byTag(String tag) {
        List<StockInfo> result = new ArrayList<>();
        for (StockInfo s : stocks) {
            if (s.getTags().contains(tag)) result.add(s);
        }
        return result;
    }

    // 업종 이름 전체 (중복 없이)
    public Set<String> allTags() {
        Set<String> tags = new LinkedHashSet<>();
        for (StockInfo s : stocks) tags.addAll(s.getTags());
        return tags;
    }
}
