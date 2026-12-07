package Event.src.stockgame.news;

import java.nio.file.Paths;
import java.util.List;

//이미지 동작 확인용 테스트 클래스
public final class NewsDemo {
    public static void main(String[] args) throws Exception {
        String dir = "news";
        boolean popup = false;
        for (String a : args) {
            if ("--popup".equals(a)) popup = true; else dir = a;
        }

        // 시간설정(테스트용이라 짧음)
        NewsConfig config = new NewsConfig()
                .newsDirectory(Paths.get(dir))
                .initialDelaySeconds(2)
                .intervalSeconds(20)
                .followUpDelaySeconds(10);

        // 뉴스 불러옴
        List<NewsEvent> events = NewsRepository.load(config.getNewsDirectory());
        System.out.println("뉴스 " + events.size() + "건 로드 완료\n");

        // 뉴스 보여줌
        NewsPresenter presenter = popup ? new SwingNewsPopup() : new ConsoleNewsPresenter();
        NewsService service = new NewsService(config, events, presenter);

        // 변동률. 테스트용이니까 그냥 콘솔에 띄움.
        service.addPriceChangeListener(new PriceChangeListener() {
            @Override
            public void onPriceChange(PriceChange c) { System.out.println(">>> 수치 전달: " + c + "\n"); }
        });

        // 60초 동안 실행한 뒤 멈춤
        service.start();
        Thread.sleep(60_000);
        service.stop();
    }
}
