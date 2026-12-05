package News;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Dialog;
import java.awt.Font;
import java.awt.Image;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;

//뉴스 Swing으로 뜨도록 관리함. 
public final class SwingNewsPopup implements NewsPresenter {
    private static final int MAX_IMAGE_WIDTH = 480;  
    private static final int MAX_IMAGE_HEIGHT = 270; // 이미지 크기 조절

    private final Window owner; // 팝업 기준 창. 없으면 NULL 반환

    // 창 하나마다의 자동 닫힘 상태. (뉴스와 실적 발표가 동시에 떠 있을 수 있어서 창마다 따로 가짐)
    private static final class Open {
        final Timer timer;        // 자동 닫힘 타이머
        long remainingMillis;     // 자동 닫힘까지 남은 시간
        long startedAt;           // 타이머를 (다시) 시작한 시각
        Open(Timer timer, long remainingMillis) { this.timer = timer; this.remainingMillis = remainingMillis; }
    }

    // 아래 2개는 Swing 스레드에서만 사용함. (일시정지 때 자동 닫힘 시간을 멈췄다가 이어가려고)
    private boolean paused = false;                              // 일시정지 중인지
    private final java.util.List<Open> opened = new java.util.ArrayList<Open>(); // 지금 떠 있는 창들

    public SwingNewsPopup() { this(null); }

    public SwingNewsPopup(Window owner) { this.owner = owner; }

    // Swing 화면은 Swing 스레드에서만 만들수 있으니까 invokelater로 넘김.
    @Override
    public void present(final NewsArticle article, final long autoCloseMillis, final Runnable onClosed) {
        SwingUtilities.invokeLater(() -> {
            try {
                show(article, autoCloseMillis, onClosed);
            } catch (RuntimeException e) {
                onClosed.run(); // 창을 못 띄웠어도 뉴스 진행은 멈추지 않게 함
                throw e;
            }
        });
    }

    // 일시정지: 떠 있는 뉴스창의 자동 닫힘 시간을 멈춤 (창은 그대로 떠 있음)
    @Override
    public void pause() {
        SwingUtilities.invokeLater(() -> {
            paused = true;
            for (Open o : opened) {
                if (o.timer.isRunning()) {
                    o.timer.stop();
                    o.remainingMillis = Math.max(1, o.remainingMillis - (System.currentTimeMillis() - o.startedAt));
                }
            }
        });
    }

    // 일시정지 해제: 남은 시간부터 이어서 흐름
    @Override
    public void resume() {
        SwingUtilities.invokeLater(() -> {
            paused = false;
            for (Open o : opened) {
                if (!o.timer.isRunning()) startTimer(o);
            }
        });
    }

    // 남은 시간으로 자동 닫힘 타이머 (다시) 시작
    private void startTimer(Open o) {
        o.timer.setInitialDelay((int) Math.min(Math.max(1, o.remainingMillis), Integer.MAX_VALUE));
        o.startedAt = System.currentTimeMillis();
        o.timer.restart();
    }

    // 팝업 창 만들어서 띄우기
    private void show(NewsArticle a, long autoCloseMillis, Runnable onClosed) {
        final JDialog dialog = new JDialog(owner, a.getWindowTitle(), Dialog.ModalityType.MODELESS);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE); // 창 X 버튼도 확인 버튼처럼 닫힘으로 처리

        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        // 제목 글자 설정. 크기나 폰트 변경 가능
        JLabel title = new JLabel("<html><body style='width:" + MAX_IMAGE_WIDTH + "px'><b>"
                + escape(a.getTitle()) + "</b></body></html>");
        title.setFont(title.getFont().deriveFont(Font.PLAIN, 16f));
        content.add(title, BorderLayout.NORTH);

        // 가운데. 이미지, 본문. 크기나 폰트 변경 가능
        JPanel center = new JPanel(new BorderLayout(0, 8));
        ImageIcon icon = toIcon(a.getImage());
        if (icon != null) {
            center.add(new JLabel(icon, SwingConstants.CENTER), BorderLayout.NORTH);
        }
        if (!a.getBody().isEmpty()) {
            // 본문이 길면(실적 발표 등) 칸을 늘림. 5줄 ~ 14줄
            int lines = a.getBody().split("\n", -1).length + a.getBody().length() / 45;
            JTextArea text = new JTextArea(a.getBody(), Math.min(14, Math.max(5, lines)), 40);
            text.setEditable(false);
            text.setLineWrap(true);
            text.setWrapStyleWord(true);
            center.add(new JScrollPane(text), BorderLayout.CENTER);
        }
        content.add(center, BorderLayout.CENTER);

        // 아래에 확인 버튼 있음. 확인 누르면 닫힘.
        JButton close = new JButton("확인");
        close.addActionListener(e -> dialog.dispose());
        JPanel south = new JPanel();
        south.add(close);
        content.add(south, BorderLayout.SOUTH);

        // 크기와 위치 정하고 띄우기
        dialog.setContentPane(content);
        dialog.pack();
        dialog.setLocationRelativeTo(owner);
        if (!opened.isEmpty()) { // 다른 창이 떠 있으면 살짝 비켜서 띄움 (완전히 가리지 않게)
            java.awt.Point p = dialog.getLocation();
            dialog.setLocation(p.x + 40 * opened.size(), p.y + 40 * opened.size());
        }

        // 일정 시간 동안 안 닫으면 자동으로 닫음. (일시정지 중에 떴다면 재개할 때 시작함)
        final Timer timer = new Timer(1, e -> dialog.dispose());
        timer.setRepeats(false);
        final Open state = new Open(timer, autoCloseMillis);
        opened.add(state);

        // 어떤 방식으로 닫히든(확인 버튼, 창 X 버튼, 자동 닫힘) 여기로 옴. 타이머 멈추고 닫혔다고 알림.
        dialog.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                timer.stop();
                opened.remove(state);
                onClosed.run();
            }
        });

        dialog.setVisible(true);
        if (!paused) startTimer(state);
    }

    // 이미지를 최대 크기에 맞게 줄임. 이미지가 없으면 NULL 반환함.
    private ImageIcon toIcon(BufferedImage img) {
        if (img == null) return null;
        double scale = Math.min(1.0, Math.min((double) MAX_IMAGE_WIDTH / img.getWidth(),
                (double) MAX_IMAGE_HEIGHT / img.getHeight()));
        int w = Math.max(1, (int) (img.getWidth() * scale));
        int h = Math.max(1, (int) (img.getHeight() * scale));
        return new ImageIcon(img.getScaledInstance(w, h, Image.SCALE_SMOOTH));
    }

    // 제목에 특수문자가 있어도 깨지지 않도록 조정
    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
