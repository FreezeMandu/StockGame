package News;

import java.nio.file.Path;
import java.nio.file.Paths;

//뉴스 관련 설정
public final class NewsConfig {
    private Path imageDirectory = Paths.get("news", "images"); // 직접 만든 이미지를 넣어두는 폴더 (없어도 됨)
    private long initialDelayMillis = 10_000;       // 처음 뉴스 뜨는 시간
    private long intervalMillis = 30_000;           // 뉴스창이 닫힌 뒤 다음 뉴스까지 (닫기 버튼이든 자동으로 닫히든 닫힌 순간부터 계산)
    private long autoCloseMillis = 20_000;          // 이 시간 동안 안 닫으면 뉴스창이 자동으로 닫힘
    private double positiveProbability = 0.5;       // 호재(긍정) 기사가 만들어질 기본 확률. 1 = 100%. 아이템이 이 값을 바꿈.
    private long earningsIntervalMillis = 120_000;     // 실적 발표 간격. 게임 시작/초기화부터 계산하고 일시정지 중에는 멈춤.
    private double earningsMaxChangePercent = 12.0;    // 실적 발표가 한 종목에 줄 수 있는 최대 변동률(%)
    private double maxChangePercent = 10.0;         // 기사 하나가 줄 수 있는 최대 변동률(%). 기사가 아주 강하면 이 값까지 나옴.

    public Path getImageDirectory() { return imageDirectory; }
    public long getInitialDelayMillis() { return initialDelayMillis; }
    public long getIntervalMillis() { return intervalMillis; }
    public long getAutoCloseMillis() { return autoCloseMillis; }
    public double getPositiveProbability() { return positiveProbability; }
    public double getMaxChangePercent() { return maxChangePercent; }
    public long getEarningsIntervalMillis() { return earningsIntervalMillis; }
    public double getEarningsMaxChangePercent() { return earningsMaxChangePercent; }

    
    public NewsConfig imageDirectory(Path dir) { this.imageDirectory = dir; return this; }
    public NewsConfig initialDelaySeconds(double s) { this.initialDelayMillis = toMillis(s); return this; } 
    public NewsConfig intervalSeconds(double s) { this.intervalMillis = toMillis(s); return this; }
    public NewsConfig autoCloseSeconds(double s) { this.autoCloseMillis = toMillis(s); return this; }
    public NewsConfig positiveProbability(double p) {
        if (p < 0 || p > 1) throw new IllegalArgumentException("확률은 0~1 사이여야 합니다: " + p);
        this.positiveProbability = p;
        return this;
    }
    public NewsConfig earningsIntervalSeconds(double s) { this.earningsIntervalMillis = toMillis(s); return this; }
    public NewsConfig earningsMaxChangePercent(double percent) {
        if (percent <= 0) throw new IllegalArgumentException("최대 변동률은 0보다 커야 합니다: " + percent);
        this.earningsMaxChangePercent = percent;
        return this;
    }
    public NewsConfig maxChangePercent(double percent) {
        if (percent <= 0) throw new IllegalArgumentException("최대 변동률은 0보다 커야 합니다: " + percent);
        this.maxChangePercent = percent;
        return this;
    }

    
    private static long toMillis(double seconds) {
        if (seconds <= 0) throw new IllegalArgumentException("시간은 0보다 커야 합니다: " + seconds);
        return (long) (seconds * 1000);
    } // 시간 조정용 0초 미만은 예외처리
}
