package Event.src.stockgame.news;

// 변동률 받는 쪽. 그래프에 이거 넣으면 변동률 바로 받음.
public interface PriceChangeListener {
    void onPriceChange(PriceChange change);
}
