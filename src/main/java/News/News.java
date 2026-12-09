package News;

import java.util.Random;

import Item.Item;
import Item.ItemManager;

// Main.Main 에서 쓰는 뉴스 시스템의 유일한 입구.  (api.txt 규칙: 폴더 이름과 같은 클래스 하나만 Main.Main 에서 쓰기)
//
// 사용법 (Main.Main)
//   News news = new News();
//   news.start(change -> ...);   // 게임 시작 때 한 번. change 에 종목별 변동률이 들어옴
//   news.pause();                // 일시정지 / 메인 메뉴로 나갈 때
//   news.resume();               // 일시정지 해제 / 게임 다시 시작할 때 (멈춰 있지 않으면 아무 일도 안 함)
//   news.stop();                 // 완전히 끌 때
//   news.getEarningsRemainingMillis();  // 실적 발표까지 남은 시간(ms). 카운트다운 표시용
//   news.resetEarnings();        // 목표 달성으로 게임이 초기화될 때: 실적 발표 시간을 처음으로 되돌림
//
// 아이템: 새 아이템 시스템(Item.ItemType, Main.Main.useItem)은 뉴스 확률을 건드리지 않음.
//         news.getItems() 의 ItemManager 는 뉴스 확률/변동률을 바꾸는 아이템을 나중에 넣을 때 쓰는 연결 고리 (지금은 비어 있음)
public final class News {
    private final NewsService service;
    private final ItemManager items;
    private boolean started = false;

    // 기본 설정(NewsConfig 의 기본값)으로 만듦
    public News() {
        this(new NewsConfig(), null);
    }

    // 설정을 직접 정하고 싶을 때. items 가 NULL 이면 빈 목록으로 만듦
    public News(NewsConfig config, ItemManager items) {
        if (items == null) {
            items = new ItemManager();
        }
        this.items = items;
        StockCatalog catalog = StockCatalog.defaultCatalog();
        NewsMaker maker = new NewsMaker(config, catalog, new Random());
        EarningsMaker earnings = new EarningsMaker(config, catalog);
        this.service = new NewsService(config, maker, earnings, new SwingNewsPopup(), items);
    }

    // 뉴스 시작. 이미 시작했다면 아무 일도 안 함.
    public synchronized void start(PriceChangeListener listener) {
        if (started) return;
        started = true;
        if (listener != null) service.addPriceChangeListener(listener);
        service.start();
    }

    public void pause() { service.pause(); }

    // 팝업은 한 번에 하나만 뜨게 하는 "팝업 자리" 연결. start() 전에 부를 것.
    //   tryOpen : 뉴스/실적 창을 띄워도 되면 true 를 돌려주고 자리를 차지함 (다른 창이 떠 있으면 false -> 잠시 뒤 다시 시도)
    //   onClosed: 뉴스/실적 창이 닫혀서 자리를 돌려줄 때 불림
    public void setPopupGate(java.util.function.BooleanSupplier tryOpen, Runnable onClosed) { service.setPopupGate(tryOpen, onClosed); }

    // ---- 아이템용 ----
    // 게임 속도 (2배속/0.5배속). 실적 발표 간격이 바뀜
    public void setEarningsSpeed(double speed) { service.setEarningsSpeed(speed); }

    // 즉시 실적 발표 (다른 창이 떠 있으면 닫힌 뒤 바로)
    public void triggerEarningsNow() { service.triggerEarningsNow(); }

    // 다음에 뜰 뉴스 미리 보기. 다음 뉴스는 이 기사 그대로 뜸
    public NewsArticle peekNextNews() { return service.peekNextNews(); }

    // 다음 뉴스까지 남은 시간(ms). 모르면 -1
    public long getNewsRemainingMillis() { return service.getNewsRemainingMillis(); }

    // 다른 팝업(금리 발표 등)이 떠 있는 동안 뉴스/실적 타이머를 멈춤. 떠 있는 뉴스창 자동 닫힘은 안 멈춤. release 와 짝으로
    public void hold() { service.hold(); }

    public void release() { service.release(); }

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
