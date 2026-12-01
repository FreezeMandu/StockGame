package News;

import java.nio.file.Path;
import java.nio.file.Paths;

//뉴스 관련 설정
public final class NewsConfig {
    private Path newsDirectory = Paths.get("news"); // 뉴스 폴더
    private long initialDelayMillis = 10_000;       // 처음 뉴스 뜨는 시간
    private long intervalMillis = 30_000;           // 뉴스창이 닫힌 뒤 다음 뉴스까지 (닫기 버튼이든 자동으로 닫히든 닫힌 순간부터 계산)
    private long followUpDelayMillis = 30_000;      // 첫 뉴스창이 닫힌 뒤 후속 뉴스까지
    private long autoCloseMillis = 20_000;          // 이 시간 동안 안 닫으면 뉴스창이 자동으로 닫힘
    private boolean loop = true;                    // 뉴스를 다 보여준 뒤 다시 반복할지 결정. false는 다시 안뜨게 함.

    public Path getNewsDirectory() { return newsDirectory; }
    public long getInitialDelayMillis() { return initialDelayMillis; }
    public long getIntervalMillis() { return intervalMillis; }
    public long getFollowUpDelayMillis() { return followUpDelayMillis; }
    public long getAutoCloseMillis() { return autoCloseMillis; }
    public boolean isLoop() { return loop; }

    
    public NewsConfig newsDirectory(Path dir) { this.newsDirectory = dir; return this; }
    public NewsConfig initialDelaySeconds(double s) { this.initialDelayMillis = toMillis(s); return this; } 
    public NewsConfig intervalSeconds(double s) { this.intervalMillis = toMillis(s); return this; }
    public NewsConfig followUpDelaySeconds(double s) { this.followUpDelayMillis = toMillis(s); return this; }
    public NewsConfig autoCloseSeconds(double s) { this.autoCloseMillis = toMillis(s); return this; }
    public NewsConfig loop(boolean loop) { this.loop = loop; return this; }

    
    private static long toMillis(double seconds) {
        if (seconds <= 0) throw new IllegalArgumentException("시간은 0보다 커야 합니다: " + seconds);
        return (long) (seconds * 1000);
    } // 시간 조정용 0초 미만은 예외처리
}
