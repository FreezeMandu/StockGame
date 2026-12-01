package News;

import javax.imageio.ImageIO;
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
import java.io.IOException;

//뉴스 Swing으로 뜨도록 관리함. 
public final class SwingNewsPopup implements NewsPresenter {
    private static final int MAX_IMAGE_WIDTH = 480;  
    private static final int MAX_IMAGE_HEIGHT = 270; // 이미지 크기 조절

    private final Window owner; // 팝업 기준 창. 없으면 NULL 반환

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

    // 팝업 창 만들어서 띄우기
    private void show(NewsArticle a, long autoCloseMillis, Runnable onClosed) {
        String windowTitle = a.getKind() == NewsKind.FOLLOW_UP_GOOD || a.getKind() == NewsKind.FOLLOW_UP_BAD
                ? "후속 보도" : "속보";
        final JDialog dialog = new JDialog(owner, windowTitle, Dialog.ModalityType.MODELESS);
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
        ImageIcon icon = loadIcon(a);
        if (icon != null) {
            center.add(new JLabel(icon, SwingConstants.CENTER), BorderLayout.NORTH);
        }
        if (!a.getBody().isEmpty()) {
            JTextArea text = new JTextArea(a.getBody(), 5, 40);
            text.setEditable(false);
            text.setLineWrap(true);
            text.setWrapStyleWord(true);
            center.add(new JScrollPane(text), BorderLayout.CENTER);
        }
        content.add(center, BorderLayout.CENTER);

        // 아래에 확인 버튼 있음. 확인 누르면 닫힘.
        JButton close = new JButton("확인");
        close.addActionListener(new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) { dialog.dispose(); }
        });
        JPanel south = new JPanel();
        south.add(close);
        content.add(south, BorderLayout.SOUTH);

        // 크기와 위치 정하고 띄우기
        dialog.setContentPane(content);
        dialog.pack();
        dialog.setLocationRelativeTo(owner);

        // 일정 시간 동안 안 닫으면 자동으로 닫음
        final Timer autoClose = new Timer((int) Math.min(autoCloseMillis, Integer.MAX_VALUE), e -> dialog.dispose());
        autoClose.setRepeats(false);

        // 어떤 방식으로 닫히든(확인 버튼, 창 X 버튼, 자동 닫힘) 여기로 옴. 타이머 멈추고 닫혔다고 알림.
        dialog.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                autoClose.stop();
                onClosed.run();
            }
        });

        dialog.setVisible(true);
        autoClose.start();
    }

    // 이미지 크기에 맞게 줄이는 용도. 못줄이면 NULL 반환함.
    private ImageIcon loadIcon(NewsArticle a) {
        if (a.getImagePath() == null) return null;
        try {
            BufferedImage img = ImageIO.read(a.getImagePath().toFile());
            if (img == null) return null; // 읽을 수 없는 형식이면 텍스트만 표시
            double scale = Math.min(1.0, Math.min((double) MAX_IMAGE_WIDTH / img.getWidth(),
                    (double) MAX_IMAGE_HEIGHT / img.getHeight()));
            int w = Math.max(1, (int) (img.getWidth() * scale));
            int h = Math.max(1, (int) (img.getHeight() * scale));
            return new ImageIcon(img.getScaledInstance(w, h, Image.SCALE_SMOOTH));
        } catch (IOException e) {
            return null;
        }
    }

    // 제목에 특수문자가 있어도 깨지지 않도록 조정
    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
