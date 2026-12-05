package News;

import java.util.Random;

import Item.Item;
import Item.ItemManager;
import Item.four_leaf_clover;
import Item.ice_americano;

// Main 에서 쓰는 뉴스 시스템의 유일한 입구.  (api.txt 규칙: 폴더 이름과 같은 클래스 하나만 Main 에서 쓰기)
//
// 사용법 (Main)
//   News news = new News();
//   news.start(change -> ...);   // 게임 시작 때 한 번. change 에 종목별 변동률이 들어옴
//   news.pause();                // 일시정지 / 메인 메뉴로 나갈 때
//   news.resume();               // 일시정지 해제 / 게임 다시 시작할 때 (멈춰 있지 않으면 아무 일도 안 함)
//   news.stop();                 // 완전히 끌 때
//   news.getEarningsRemainingMillis();  // 실적 발표까지 남은 시간(ms). 카운트다운 표시용
//   news.resetEarnings();        // 목표 달성으로 게임이 초기화될 때: 실적 발표 시간을 처음으로 되돌림
//
// 아이템은 news.getItems() 로 보유 여부를 바꾸면 됨.  예) news.getItems().setOwned("ice_americano", true);
public final class News {
    private final NewsService service;
    private final ItemManager items;
    private boolean started = false;

    // 기본 설정(NewsConfig 의 기본값)으로 만듦
    public News() {
        this(new NewsConfig(), null);
    }

    // 설정을 직접 정하고 싶을 때. items 가 NULL 이면 새로 만들고 아래 registerItems 의 아이템들을 등록함.
    public News(NewsConfig config, ItemManager items) {
        if (items == null) {
            items = new ItemManager();
            registerItems(items);
        }
        this.items = items;
        StockCatalog catalog = StockCatalog.defaultCatalog();
        NewsMaker maker = new NewsMaker(config, catalog, new Random());
        EarningsMaker earnings = new EarningsMaker(config, catalog);
        this.service = new NewsService(config, maker, earnings, new SwingNewsPopup(), items);
    }

    // 게임에 있는 아이템 등록하는 곳. 새 아이템을 만들면 여기에 한 줄 추가. (등록만 하면 미보유 상태)
    private static void registerItems(ItemManager items) {
        items.register(new four_leaf_clover());
        items.register(new ice_americano());
    }

    // 뉴스 시작. 이미 시작했다면 아무 일도 안 함.
    public synchronized void start(PriceChangeListener listener) {
        if (started) return;
        started = true;
        if (listener != null) service.addPriceChangeListener(listener);
        service.start();
    }

    public void pause() { service.pause(); }

    public void resume() { service.resume(); }

    public synchronized void stop() {
        service.stop();
        started = false;
    }

    // 실적 발표까지 남은 시간(ms). 화면에 카운트다운 띄울 때 사용. 일시정지 중에는 멈춘 값. 시작 전이면 -1.
    public long getEarningsRemainingMillis() { return service.getEarningsRemainingMillis(); }

    // 실적 발표 시간을 처음 간격으로 되돌림. 목표 금액 달성으로 게임이 초기화될 때 부르면 됨.
    public void resetEarnings() { service.resetEarnings(); }

    // 아이템 관리 (보유 여부 바꾸기 등)
    public ItemManager getItems() { return items; }

    // (Item 클래스를 쓰는 쪽에서 편하게 쓰라고) 등록된 아이템 이름 확인용
    public String describeItems() {
        StringBuilder sb = new StringBuilder();
        for (Item item : items.getAll()) {
            sb.append(item.getName()).append(item.isOwned() ? "(보유) " : "(미보유) ");
        }
        return sb.toString().trim();
    }
}
