package Item;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;

// 보유 아이템과 뽑기.
// - 한 번 나온 아이템은 다시 나오지 않음
// - 2배속과 0.5배속은 하나가 나오면 나머지 하나는 더 이상 나오지 않음
// - 뽑을 아이템이 남지 않으면 뽑기 불가
// - 승진해도 유지, 게임오버하면 reset() 으로 처음부터
public final class ItemInventory {

    // 뽑기 1회 가격 (원). 스탯 강화와 같은 강화 자금으로 지불
    public static final long GACHA_PRICE = 300_000;

    private final List<ItemType> owned = new ArrayList<>();                 // 뽑은 순서대로
    private final EnumSet<ItemType> used = EnumSet.noneOf(ItemType.class);  // 사용한 1회용 아이템
    private final Random random = new Random();

    // 보유 아이템 (뽑은 순서). 읽기 전용
    public List<ItemType> getOwned() {
        return Collections.unmodifiableList(owned);
    }

    public boolean has(ItemType type) {
        return owned.contains(type);
    }

    public boolean isUsed(ItemType type) {
        return used.contains(type);
    }

    // 보유 중이고 아직 안 쓴 1회용 아이템인지
    public boolean isUsable(ItemType type) {
        return has(type) && !type.isPermanent() && !isUsed(type);
    }

    // 1회용 아이템 사용 처리 (반투명 표시)
    public void markUsed(ItemType type) {
        if (has(type) && !type.isPermanent()) {
            used.add(type);
        }
    }

    // 지금 뽑을 수 있는 아이템 목록
    public List<ItemType> getDrawPool() {
        List<ItemType> pool = new ArrayList<>();
        for (ItemType type : ItemType.values()) {
            if (has(type)) continue;
            // 2배속과 0.5배속은 둘 중 하나만
            if (type == ItemType.SPEED_2X && has(ItemType.SPEED_HALF)) continue;
            if (type == ItemType.SPEED_HALF && has(ItemType.SPEED_2X)) continue;
            pool.add(type);
        }
        return pool;
    }

    public boolean canDraw() {
        return !getDrawPool().isEmpty();
    }

    // 랜덤으로 하나 뽑아서 보유 목록에 추가. 뽑을 게 없으면 null
    public ItemType draw() {
        List<ItemType> pool = getDrawPool();
        if (pool.isEmpty()) return null;
        ItemType type = pool.get(random.nextInt(pool.size()));
        owned.add(type);
        return type;
    }

    // 테스트/디버그용: 특정 아이템을 바로 얻음 (이미 있으면 무시)
    public void give(ItemType type) {
        if (!has(type)) owned.add(type);
    }

    // 게임오버: 아이템 전부 초기화
    public void reset() {
        owned.clear();
        used.clear();
    }
}
