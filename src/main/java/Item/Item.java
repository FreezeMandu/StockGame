package Item;

// 아이템 여기서 상속해가서 추가하면 됨.
public abstract class Item {
    private final String id;      // 아이템 구분용 이름 )
    private final String name;    // 화면에 보여줄 이름
    private volatile boolean owned; // 보유 여부. 

    protected Item(String id, String name) {
        this.id = id;
        this.name = name;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public boolean isOwned() { return owned; }
    public void setOwned(boolean owned) { this.owned = owned; }

    // 뉴스에서 가져갈 메소드임. 값이 있으면 가져감.

    public final double applyGoodProbability(double probability) {
        return owned ? modifyGoodProbability(probability) : probability;
    }

    public final double applyChangePercent(String stockCode, double percent) {
        return owned ? modifyChangePercent(stockCode, percent) : percent;
    }

    // 아래는 아이템을 만들 때 필요한 것만 덮어쓰자. 안 덮어쓰면 아무 영향 없음

    // 후속 뉴스에서 호재가 나올 확률 바꾸기. return probability + 0.05; (50% -> 55%)
    protected double modifyGoodProbability(double probability) { return probability; }

    // 종목 변동률(%) 바꾸기. 예) 8.0 이 들어오면 +8%, -9.5 면 -9.5%. 종목코드로 특정 종목만 골라서 바꿀 수도 있음.
    protected double modifyChangePercent(String stockCode, double percent) { return percent; }
}
