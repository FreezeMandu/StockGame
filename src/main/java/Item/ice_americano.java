package Item;

// 예시 아이템: 보유하면 후속 뉴스에서 호재가 나올 확률이 +5%p. 새 아이템 만들 때 복사해서 쓰면 됨.
public final class ice_americano extends Item {
    public ice_americano() {
        super("ice_americano", "아이스 아메리카노");
    }

    @Override
    protected double modifyGoodProbability(double probability) {
        return probability + 0.05; // 0.5(50%) -> 0.55(55%)
    }
}
