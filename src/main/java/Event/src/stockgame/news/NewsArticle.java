package Event.src.stockgame.news;
import java.nio.file.Path;

// 뉴스 띄우기. 이미지랑 기사, 제목 등등
public final class NewsArticle {
    private final String eventId;     // 뉴스 폴더 지정
    private final NewsKind kind;      // 뉴스 종류 지정
    private final String title;       // 제목
    private final String body;        // 본문
    private final Path imagePath;     // 이미지 파일 (없으면 NULL반환함.)
    private final StockImpact impact; // 전달할 수치 (없으면 NULL반환함.)

    public NewsArticle(String eventId, NewsKind kind, String title, String body,
                       Path imagePath, StockImpact impact) {
        this.eventId = eventId;
        this.kind = kind;
        this.title = title;
        this.body = body;
        this.imagePath = imagePath;
        this.impact = impact;
    }

    public String getEventId() { return eventId; }
    public NewsKind getKind() { return kind; }
    public String getTitle() { return title; }
    public String getBody() { return body; }
    public Path getImagePath() { return imagePath; }
    public StockImpact getImpact() { return impact; }

    // 뉴스 수치 전송 여부 결정
    public boolean hasImpact() { return impact != null; }

    @Override
    public String toString() { return "NewsArticle[" + eventId + ", " + kind + ", " + title + "]"; }
}
