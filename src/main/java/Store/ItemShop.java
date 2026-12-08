package Store;

import java.util.ArrayList;
import java.util.List;

import Item.Item;
import Item.ItemManager;

// 아이템 상점. 판매 목록, 가격 계산, 구매 처리를 담당함. (화면은 GUIPack.ShopDialog 가 그림)
// 가격은 "현재 시작 자금"의 비율이라서, 승진해서 시작 자금이 커지면 같이 비싸짐.
// 새 아이템을 팔고 싶으면: Item 을 상속한 클래스를 만들고 -> Main.Main 에서 ItemManager 에 등록 -> 아래 ENTRIES 에 한 줄 추가.
public final class ItemShop {

    // 판매 상품 한 줄: 어떤 아이템인지, 가격 비율, 화면에 보여줄 설명
    public static final class Entry {
        private final String itemId;
        private final double priceRate; // 시작 자금 대비 가격 비율 (0.1 = 10%)
        private final String description;

        private Entry(String itemId, double priceRate, String description) {
            this.itemId = itemId;
            this.priceRate = priceRate;
            this.description = description;
        }

        public String getItemId() { return itemId; }
        public String getDescription() { return description; }
    }

    // 구매 결과. GUI 에서 적절한 문장으로 바꿔서 보여주면 됨.
    public enum Result {
        SUCCESS,          // 구매 성공
        ALREADY_OWNED,    // 이미 가지고 있음
        NOT_ENOUGH_MONEY, // 보유 현금 부족
        WOULD_GAME_OVER   // 사면 총 재산이 게임오버 기준 이하가 되어서 막음
    }

    // 상점이 플레이어 돈을 다룰 때 쓰는 창구. Main.Main 이 구현해서 넘겨줌.
    public interface Wallet {
        double balance();          // 보유 현금
        double spendable();        // 게임오버가 되지 않는 선에서 쓸 수 있는 최대 금액
        void pay(double amount);   // 현금 차감
    }

    // 판매 목록 (표시 순서)
    private static final List<Entry> ENTRIES = List.of(
            new Entry("ice_americano", 0.05, "후속 뉴스에서 호재가 나올 확률 +5%p"),
            new Entry("four_leaf_clover", 0.10, "악재 뉴스의 하락폭이 절반으로 줄어듦")
    );

    private final ItemManager items;

    public ItemShop(ItemManager items) {
        this.items = items;
    }

    public List<Entry> getEntries() {
        return new ArrayList<Entry>(ENTRIES);
    }

    public Item getItem(Entry entry) {
        return items.get(entry.itemId);
    }

    public boolean isOwned(Entry entry) {
        return items.isOwned(entry.itemId);
    }

    // 가격: 시작 자금 * 비율, 1,000원 단위로 반올림
    public long priceOf(Entry entry, double startMoney) {
        return Math.round(startMoney * entry.priceRate / 1000.0) * 1000L;
    }

    // 구매. 성공하면 현금을 빼고 아이템을 보유 상태로 바꿈.
    public Result buy(Entry entry, double startMoney, Wallet wallet) {
        if (items.isOwned(entry.itemId)) {
            return Result.ALREADY_OWNED;
        }
        long price = priceOf(entry, startMoney);
        if (wallet.balance() < price) {
            return Result.NOT_ENOUGH_MONEY;
        }
        if (wallet.spendable() < price) {
            return Result.WOULD_GAME_OVER;
        }
        wallet.pay(price);
        items.setOwned(entry.itemId, true);
        return Result.SUCCESS;
    }

    // 모든 아이템 보유 해제 (게임오버로 처음부터 다시 시작할 때)
    public void resetAll() {
        for (Item item : items.getAll()) {
            item.setOwned(false);
        }
    }
}
