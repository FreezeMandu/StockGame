package News;

import java.nio.file.Paths;
import java.util.List;

import Item.*;

//이미지 동작 확인용 테스트 클래스 (뉴스창 닫힘 타이밍, 아이템 효과 확인용. 확인이 끝나면 삭제해도 됨)
public final class NewsDemo {
    public static void main(String[] args) throws Exception {
        String dir = args.length > 0 ? args[0] : "news"; // 뉴스 폴더 확인용

        // 시간설정
        NewsConfig config = new NewsConfig()
                .newsDirectory(Paths.get(dir))
                .initialDelaySeconds(2)
                .intervalSeconds(5)       // 뉴스창이 닫힌 뒤 다음 뉴스까지
                .followUpDelaySeconds(5)  // 첫 뉴스창이 닫힌 뒤 후속 뉴스까지
                .autoCloseSeconds(10);    // 안 닫으면 자동으로 닫힐 때까지

        // 뉴스 불러옴
        List<NewsEvent> events = NewsRepository.load(config.getNewsDirectory());
        System.out.println("뉴스 " + events.size() + "건 로드 완료\n");

        // 아이템 등록. 보유한 것만 효과가 있음. (테스트용으로 둘 다 보유 처리)
        ItemManager items = new ItemManager();
        items.register(new four_leaf_clover());
        items.register(new ice_americano());
        items.setOwned("four_leaf_clover", true);
        items.setOwned("ice_americano", true);
        for (Item item : items.getAll()) {
            System.out.println("아이템: " + item.getName() + " (" + (item.isOwned() ? "보유" : "미보유") + ")");
        }
        System.out.println();

        // 뉴스 보여줌
        NewsService service = new NewsService(config, events, new SwingNewsPopup(), items);

        // 변동률. 테스트용이니까 그냥 콘솔에 띄움. (아이템 효과가 반영된 값)
        service.addPriceChangeListener(new PriceChangeListener() {
            @Override
            public void onPriceChange(PriceChange c) { System.out.println(">>> 수치 전달: " + c + "\n"); }
        });

        // 120초 동안 실행한 뒤 멈춤
        service.start();
        Thread.sleep(120_000);
        service.stop();
    }
}
