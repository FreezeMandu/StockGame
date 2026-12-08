package Event;

import java.util.List;
import java.util.function.BooleanSupplier;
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
    // 금리 발표 창 자동 닫힘 시간 (초). 이 시간 동안 안 닫으면 자동으로 닫힘 (뉴스 창과 같음)
    private static final int AUTO_CLOSE = 20;
    // 현재 금리 변동률
    private double rateChange = 0;
    private long rateEndTime = 0;

    // 금리 발표 창이 떠 있는 동안 뉴스/실적 타이머를 멈추고 다시 흐르게 하는 기능
    private Runnable pauseNews = () -> {};
    private Runnable resumeNews = () -> {};
    // 팝업 자리 받기 / 돌려주기 (뉴스, 실적, 금리 창은 한 번에 하나만). 기본은 항상 받을 수 있음
    private BooleanSupplier popupGate = () -> true;
    private Runnable popupClosed = () -> {};
    
    // 마지막 금리 발표 창을 닫은 시간
    private long lastRateTime = System.currentTimeMillis();
    // 게임 일시정지 중인지 (메뉴, 상점, 승진 화면 등). 게임 시작 전에는 멈춘 상태로 시작
    private boolean userPaused = true;
    // 다른 팝업(뉴스/실적 창) 때문에 멈춘 횟수
    private int holds = 0;
    // 금리 발표 카운트다운을 멈춘 시각 (0 이면 흐르는 중). 일시정지 또는 다른 팝업 때문에 멈춤
    private long frozenAt = lastRateTime;
    // 게임 일시정지한 시각 (0 이면 진행 중). 금리 효과 지속 시간은 게임 일시정지 때만 멈춤
    // (뉴스 창이 떠 있어도 주식 시장은 계속 움직이므로 이미 시작된 금리 효과는 원래 시간대로 끝남)
    private long userPausedAt = lastRateTime;
    // 금리 발표 창
    private JDialog rateDialog;
    // 게임 속도 (1 = 보통, 2 = 2배속, 0.5 = 0.5배속). 금리 발표 간격과 금리 효과 시간이 이 배수만큼 빨라지거나 느려짐
    private double speed = 1.0;
    // 금리 발표 창 자동 닫힘 타이머. 게임 일시정지 중에는 멈추고 남은 시간부터 이어서 흐름
    private Timer autoCloseTimer;
    private long autoCloseRemaining;   // 자동 닫힘까지 남은 시간(ms)
    private long autoCloseStartedAt;   // 자동 닫힘 타이머를 (다시) 시작한 시각
    
    // Main에서 뉴스 제어 기능을 전달받음 (금리 발표 창이 떠 있는 동안 뉴스/실적 타이머 정지용)
    public void setNewsControl(Runnable pause, Runnable resume) {
        pauseNews = pause;
        resumeNews = resume;
    }

    // Main에서 팝업 자리 관리 기능을 전달받음. tryOpen 이 false 면 다른 창이 떠 있는 것이라 이번엔 발표 안 함
    public void setPopupGate(BooleanSupplier tryOpen, Runnable onClosed) {
        popupGate = tryOpen;
        popupClosed = onClosed;
    }

    // 현재 속도에서의 금리 발표 간격(ms)
    private long intervalMillis() {
        return (long) (INTERVAL * 1000L / speed);
    }

    // 게임 속도 바꾸기 (2배속/0.5배속 아이템). 남은 시간도 같은 비율로 바뀜. 예) 40초 남았을 때 2배속 -> 20초
    public void setSpeed(double newSpeed) {
        if (newSpeed <= 0 || newSpeed == speed) {
            return;
        }
        long ref = (frozenAt != 0) ? frozenAt : System.currentTimeMillis();
        long remaining = Math.max(0, intervalMillis() - (ref - lastRateTime));
        long scaled = (long) (remaining * speed / newSpeed);
        speed = newSpeed;
        lastRateTime = ref - (intervalMillis() - scaled);
    }

    // 즉시 금리 발표 (은행잎 아이템). 다른 창이 떠 있거나 멈춰 있으면 그게 끝나자마자 발표됨.
    // 이미 발표 창이 떠 있으면 false
    public boolean triggerNow() {
        if (isAnnouncing()) {
            return false;
        }
        long ref = (frozenAt != 0) ? frozenAt : System.currentTimeMillis();
        lastRateTime = ref - intervalMillis();
        return true;
    }

    // 카운트다운이 멈춰 있어야 하는지
    private boolean frozen() {
        return userPaused || holds > 0;
    }

    // 카운트다운 멈춤 (흐르던 상태 -> 멈춘 상태로 바뀔 때만 시각 기록)
    private void freezeCountdown() {
        if (frozenAt == 0) {
            frozenAt = System.currentTimeMillis();
        }
    }

    // 카운트다운 재개: 멈춰 있던 시간만큼 기준 시각을 뒤로 밀어서, 남은 시간부터 이어서 흐름
    private void unfreezeCountdown() {
        if (frozenAt == 0) {
            return;
        }
        lastRateTime += System.currentTimeMillis() - frozenAt;
        frozenAt = 0;
    }

    // 일시정지: 다음 금리 발표까지 남은 시간과 금리 효과 시간을 멈춤 (메뉴, 상점, 승진 화면 등)
    public void pause() {
        if (userPaused) {
            return;
        }
        userPaused = true;
        userPausedAt = System.currentTimeMillis();
        freezeCountdown();
        // 떠 있는 금리 발표 창의 자동 닫힘도 멈춤
        if (autoCloseTimer != null && autoCloseTimer.isRunning()) {
            autoCloseTimer.stop();
            autoCloseRemaining = Math.max(1, autoCloseRemaining - (userPausedAt - autoCloseStartedAt));
        }
    }

    // 재개: 남은 시간부터 이어서 흐름. 다른 팝업이 떠 있으면 카운트다운은 그 창이 닫힐 때까지 계속 멈춤
    public void resume() {
        if (!userPaused) {
            return;
        }
        userPaused = false;
        long pausedFor = System.currentTimeMillis() - userPausedAt;
        if (rateEndTime > userPausedAt) {
            rateEndTime += pausedFor; // 금리 효과가 남아 있었다면 남은 만큼 이어서 적용
        }
        userPausedAt = 0;
        if (!frozen()) {
            unfreezeCountdown();
        }
        // 금리 발표 창이 떠 있으면 자동 닫힘을 남은 시간부터 다시 시작
        if (autoCloseTimer != null && !autoCloseTimer.isRunning() && isAnnouncing()) {
            startAutoClose();
        }
    }

    // 남은 시간으로 자동 닫힘 타이머 (다시) 시작
    private void startAutoClose() {
        autoCloseTimer.setInitialDelay((int) Math.max(1, autoCloseRemaining));
        autoCloseStartedAt = System.currentTimeMillis();
        autoCloseTimer.restart();
    }

    // 다른 팝업(뉴스/실적 창)이 떠 있는 동안 금리 발표 카운트다운을 멈춤. release 와 짝으로 부를 것
    public void hold() {
        holds++;
        freezeCountdown();
    }

    // hold 해제. 일시정지 중이 아니고 다른 hold 도 없으면 이어서 흐름
    public void release() {
        if (holds == 0) {
            return;
        }
        holds--;
        if (!frozen()) {
            unfreezeCountdown();
        }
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
        long now = (frozenAt != 0) ? frozenAt : System.currentTimeMillis();
        return Math.max(0, intervalMillis() - (now - lastRateTime));
    }

    // 금리 발표 확인
    public void checkRate(List<Double> changeRates, Component parent) {
        long currentTime = System.currentTimeMillis();

        // 일시정지 중이거나 다른 팝업이 떠 있으면 발표하지 않음
        if (frozen()) {
            return;
        }

        // 이미 발표 창이 열려 있다면 중복 발표 방지
        if (rateDialog != null && rateDialog.isDisplayable()) {
            return;
        }
        // 마지막 발표 창을 닫은 후 60초가 지나지 않았다면 종료
        if (currentTime - lastRateTime < intervalMillis()) {
            return;
        }
        // 팝업 자리를 못 받으면(뉴스/실적 창이 방금 떴으면) 이번엔 넘어가고 다음 확인 때 다시 시도
        if (!popupGate.getAsBoolean()) {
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
        rateEndTime = System.currentTimeMillis() + (long) (RATE_DURATION * 1000L / speed);

        // 금리 발표 중 뉴스/실적 타이머 정지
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

        // 20초 동안 안 닫으면 자동으로 닫음 (확인 버튼, X 버튼, 자동 닫힘 모두 아래 windowClosed 로 감)
        final JDialog dialog = rateDialog;
        autoCloseTimer = new Timer(AUTO_CLOSE * 1000, ev -> dialog.dispose());
        autoCloseTimer.setRepeats(false);
        autoCloseRemaining = AUTO_CLOSE * 1000L;

        rateDialog.addWindowListener(new WindowAdapter() {
            public void windowClosed(WindowEvent e) {
                // 자동 닫힘 타이머 정리
                if (autoCloseTimer != null) {
                    autoCloseTimer.stop();
                    autoCloseTimer = null;
                }
                lastRateTime = (frozenAt != 0) ? frozenAt : System.currentTimeMillis(); // 다음 발표까지 대기 (멈춘 중에 닫았으면 멈춘 시각 기준)
                rateDialog = null;
                popupClosed.run(); // 팝업 자리 먼저 돌려주고
            	resumeNews.run(); // 뉴스/실적 타이머 재개
            }
        });
        rateDialog.setVisible(true);
        startAutoClose();
    }

    // 현재 금리 변동률 반환
    public double getRateChange() {

        // 적용 시간이 지났다면 금리 변동률 초기화 (일시정지 중에는 멈춘 시각 기준)
        long now = (userPausedAt != 0) ? userPausedAt : System.currentTimeMillis();
        if (now >= rateEndTime) {
            rateChange = 0;
        }

        return rateChange;
    }
}