package News;

import java.awt.image.BufferedImage;

// 뉴스 띄우기. 이미지랑 기사, 제목 등등
public final class NewsArticle {
    private final String title;       // 제목
    private final String body;        // 본문
    private final BufferedImage image;// 이미지 (없으면 NULL반환함.)
    private final String windowTitle; // 뉴스창 제목줄에 쓸 이름 ("속보", "실적 발표" 등)
    private final StockImpact impact; // 기사를 분석해서 나온 종목별 변동률 (영향받는 종목이 없으면 NULL반환함.)

    public NewsArticle(String title, String body, BufferedImage image, StockImpact impact) {
        this(title, body, image, impact, "속보");
    }

    public NewsArticle(String title, String body, BufferedImage image, StockImpact impact, String windowTitle) {
        this.windowTitle = windowTitle;
        this.title = title;
        this.body = body;
        this.image = image;
        this.impact = impact;
    }

    public String getTitle() { return title; }
    public String getBody() { return body; }
    public BufferedImage getImage() { return image; }
    public String getWindowTitle() { return windowTitle; }
    public StockImpact getImpact() { return impact; }

    // 뉴스 수치 전송 여부 결정
    public boolean hasImpact() { return impact != null; }

    @Override
    public String toString() { return "NewsArticle[" + title + "]"; }
}
