package News;

import java.util.List;

// 종목 하나의 정보. 기사를 만들 때(회사 이름, 업종)와 기사를 분석할 때(어떤 종목 이야기인지) 같이 씀.
public final class StockInfo {
    private final String code;          // 종목 코드. Main.Main 의 Stock 코드와 똑같아야 함
    private final String name;          // 회사 이름. Main.Main 의 Stock 이름과 똑같이 (띄어쓰기도)
    private final List<String> tags;    // 속한 업종들. 첫 번째가 대표 업종 (이미지 이름 등에 씀)
    private final List<String> aliases; // 기사에서 이 회사를 부르는 다른 이름들 (띄어쓰기는 무시됨)

    public StockInfo(String code, String name, List<String> tags, List<String> aliases) {
        this.code = code;
        this.name = name;
        this.tags = List.copyOf(tags);
        this.aliases = List.copyOf(aliases);
    }

    public String getCode() { return code; }
    public String getName() { return name; }
    public List<String> getTags() { return tags; }
    public List<String> getAliases() { return aliases; }

    // 대표 업종
    public String getSector() { return tags.get(0); }
}
