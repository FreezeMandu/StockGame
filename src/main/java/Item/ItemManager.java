package Item;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

// 아이템 전체 관리. 아이템을 등록해 두고, 보유 여부를 바꾸고, 보유한 아이템 효과를 한꺼번에 적용함.
public final class ItemManager {
    private final List<Item> items = new CopyOnWriteArrayList<Item>(); // 등록한 순서 = 효과가 적용되는 순서

    // 아이템 등록. id 가 겹치면 오류
    public void register(Item item) {
        if (find(item.getId()) != null) {
            throw new IllegalArgumentException("이미 등록된 아이템 id 입니다: " + item.getId());
        }
        items.add(item);
    }

    // id 로 아이템 찾기. 없으면 오류
    public Item get(String id) {
        Item item = find(id);
        if (item == null) {
            throw new IllegalArgumentException("등록되지 않은 아이템 id 입니다: " + id);
        }
        return item;
    }

    // 보유 상태 바꾸기 (아이템 구매/판매/사용 등에서 부르면 됨)
    public void setOwned(String id, boolean owned) { get(id).setOwned(owned); }

    public boolean isOwned(String id) { return get(id).isOwned(); }

    // 등록된 아이템 전체 / 보유 중인 아이템만 (복사본)
    public List<Item> getAll() { return new ArrayList<Item>(items); }

    public List<Item> getOwned() {
        List<Item> owned = new ArrayList<Item>();
        for (Item item : items) {
            if (item.isOwned()) owned.add(item);
        }
        return owned;
    }

    // 호재 확률에 보유한 아이템 효과를 순서대로 적용. 결과는 0~1 사이로 맞춤.
    public double applyGoodProbability(double base) {
        double p = base;
        for (Item item : items) {
            p = item.applyGoodProbability(p);
        }
        return Math.max(0.0, Math.min(1.0, p));
    }

    // 한 종목의 변동률(%)에 보유한 아이템 효과를 순서대로 적용
    public double applyChangePercent(String stockCode, double base) {
        double percent = base;
        for (Item item : items) {
            percent = item.applyChangePercent(stockCode, percent);
        }
        return percent;
    }

    private Item find(String id) {
        for (Item item : items) {
            if (item.getId().equals(id)) return item;
        }
        return null;
    }
}
