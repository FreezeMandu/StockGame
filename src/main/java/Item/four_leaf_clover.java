package Item;

// 예시 아이템: 보유하면 악재가 떴을때 변동률이 반으로 줄어듬.
public final class four_leaf_clover extends Item {
    public four_leaf_clover() {
        super("four_leaf_clover", "네잎클로버");
    }

    @Override
    protected double modifyChangePercent(String stockCode, double percent) {
        return percent < 0 ? percent * 0.5 : percent;
    }
}
