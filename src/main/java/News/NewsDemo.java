package News;

import java.nio.file.Paths;
import java.util.List;

//이미지 동작 확인용 테스트 클래스
public final class NewsDemo {
	public static void main_news(String[] args) throws Exception {
	    main_news(args, null);
	}
	public static void main_news(
	        String[] args,
	        PriceChangeListener mainListener
	) throws Exception {
	    String dir = "news";
	    boolean popup = false;
	
	    for (String a : args) {
	        if ("--popup".equals(a)) {
	            popup = true;
	        } else {
	            dir = a;
	        }
	    }
	    // 시간 설정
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
	
	    // 변동률 콘솔 출력
	    service.addPriceChangeListener(new PriceChangeListener() {
	        @Override
	        public void onPriceChange(PriceChange c) {
	            System.out.println(">>> 수치 전달: " + c + "\n");
	        }
	    });
	
	    // Main에서 전달받은 리스너 등록
	    if (mainListener != null) {
	        service.addPriceChangeListener(mainListener);
	    }
	    // 60초 실행한 후 멈춤
	    service.start();
	    Thread.sleep(60_000);
	    service.stop();
	}
}
