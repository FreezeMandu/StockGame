package Event;

import java.util.List;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

public class Rate {
    // 금리 발표 주기 (초)
    private static final int INTERVAL = 60;
    // 금리 변동률 설정
    private static final double RATE_CHANGE = 3.0;
    // 금리 변동 지속 시간 (초)
    private static final int RATE_DURATION = 5;
    // 현재 금리 변동률
    private double rateChange = 0;
    private long rateEndTime = 0;

    // 뉴스 일시정지 및 재개 기능
    private Runnable pauseNews = () -> {};
    private Runnable resumeNews = () -> {};
    
    // 마지막 금리 발표 창을 닫은 시간
    private long lastRateTime = System.currentTimeMillis();
    // 일시정지한 시각 (0 이면 진행 중). 게임 시작 전에는 시간이 흐르지 않도록 멈춘 상태로 시작
    private long pausedAt = lastRateTime;
    // 금리 발표 창
    private JDialog rateDialog;
    
    // Main에서 뉴스 제어 기능을 전달받음
    public void setNewsControl(Runnable pause, Runnable resume) {
        pauseNews = pause;
        resumeNews = resume;
    }

    // 일시정지: 다음 금리 발표까지 남은 시간과 금리 효과 시간을 멈춤 (메뉴, 상점, 승진 화면 등)
    public void pause() {
        if (pausedAt == 0) {
            pausedAt = System.currentTimeMillis();
        }
    }

    // 재개: 멈춰 있던 시간만큼 기준 시각을 뒤로 밀어서, 남은 시간부터 이어서 흐름
    public void resume() {
        if (pausedAt == 0) {
            return;
        }
        long pausedFor = System.currentTimeMillis() - pausedAt;
        lastRateTime += pausedFor;
        if (rateEndTime > pausedAt) {
            rateEndTime += pausedFor; // 금리 효과가 남아 있었다면 남은 만큼 이어서 적용
        }
        pausedAt = 0;
    }

    // 금리 발표 창이 떠 있는 중인지
    public boolean isAnnouncing() {
        return rateDialog != null && rateDialog.isDisplayable();
    }

    // 다음 금리 발표까지 남은 시간(ms). 화면 카운트다운용. 일시정지 중에는 멈춘 값. 발표 창이 떠 있는 동안은 0
    public long getRemainingMillis() {
        if (isAnnouncing()) {
            return 0;
        }
        long now = (pausedAt != 0) ? pausedAt : System.currentTimeMillis();
        return Math.max(0, INTERVAL * 1000L - (now - lastRateTime));
    }

    // 금리 발표 확인
    public void checkRate(List<Double> changeRates, Component parent) {
        long currentTime = System.currentTimeMillis();

        // 일시정지 중이면 발표하지 않음
        if (pausedAt != 0) {
            return;
        }

        // 이미 발표 창이 열려 있다면 중복 발표 방지
        if (rateDialog != null && rateDialog.isDisplayable()) {
            return;
        }
        // 마지막 발표 창을 닫은 후 60초가 지나지 않았다면 종료
        if (currentTime - lastRateTime < INTERVAL * 1000) {
            return;
        }
        // 전체 주식 변동률 합계
        double totalChangeRate = 0;
        for (double change : changeRates) {
            totalChangeRate += change;
        }
        String message;

        // 변동률 합계에 따라 금리 결정
        if (totalChangeRate > 0) {
            rateChange = -RATE_CHANGE;
            message = "금리 상승!\n전체 주식 하락 효과";
        }
        else if (totalChangeRate < 0) {
            rateChange = RATE_CHANGE;
            message = "금리 하락!\n전체 주식 상승 효과";
        }
        else {
            rateChange = 0;
            message = "금리 변동 없음!";
        }
        // 금리 변동 지속 시간 설정
        rateEndTime = System.currentTimeMillis() + RATE_DURATION * 1000L;

        // 금리 발표 중 뉴스 일시정지
        pauseNews.run();
        // 금리 발표 창 생성
        JFrame frame = (JFrame) SwingUtilities.getWindowAncestor(parent);
        rateDialog = new JDialog(frame, "금리 발표", false);
        JLabel titleLabel = new JLabel("금리 발표", JLabel.CENTER);
        titleLabel.setFont(new Font("맑은 고딕", Font.BOLD, 24));

        JLabel messageLabel = new JLabel(
            "<html><center>"
            + message.replace("\n", "<br>")
            + "<br><br>전체 주식 변동률 합계: "
            + String.format("%.2f", totalChangeRate) + "%"
            + "</center></html>",
            JLabel.CENTER
        );

        messageLabel.setFont(new Font("맑은 고딕", Font.PLAIN, 18));
        JButton closeButton = new JButton("확인");
        closeButton.setFont(new Font("맑은 고딕", Font.BOLD, 16));
        closeButton.addActionListener(e -> rateDialog.dispose());

        JPanel panel = new JPanel(new BorderLayout(10, 20));
        panel.setBorder(BorderFactory.createEmptyBorder(25, 30, 25, 30));

        panel.add(titleLabel, BorderLayout.NORTH);
        panel.add(messageLabel, BorderLayout.CENTER);
        panel.add(closeButton, BorderLayout.SOUTH);

        rateDialog.add(panel);
        rateDialog.setSize(350, 300);
        rateDialog.setLocationRelativeTo(parent);

        // 창을 닫으면 그 시점부터 60초 다시 측정
        rateDialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

        rateDialog.addWindowListener(new WindowAdapter() {
            public void windowClosed(WindowEvent e) {
            	resumeNews.run(); // 뉴스 재개
                lastRateTime = (pausedAt != 0) ? pausedAt : System.currentTimeMillis(); // 다음 발표까지 대기 (일시정지 중에 닫았으면 멈춘 시각 기준)
                rateDialog = null;
            }
        });
        rateDialog.setVisible(true);
    }

    // 현재 금리 변동률 반환
    public double getRateChange() {

        // 적용 시간이 지났다면 금리 변동률 초기화 (일시정지 중에는 멈춘 시각 기준)
        long now = (pausedAt != 0) ? pausedAt : System.currentTimeMillis();
        if (now >= rateEndTime) {
            rateChange = 0;
        }

        return rateChange;
    }
}