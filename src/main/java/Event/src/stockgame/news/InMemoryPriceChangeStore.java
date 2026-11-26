package Event.src.stockgame.news;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

// 그래프로 수치 전송 전 임시 저장
public final class InMemoryPriceChangeStore implements PriceChangeListener {
    private final List<PriceChange> changes = new CopyOnWriteArrayList<PriceChange>();

    // 수치가 전달되면 목록에 추가
    @Override
    public void onPriceChange(PriceChange change) {
        changes.add(change);
    }

    // 저장된 수치 목록(복사)
    public List<PriceChange> getAll() { return new ArrayList<PriceChange>(changes); }

    public int size() { return changes.size(); }

    public void clear() { changes.clear(); }
}
