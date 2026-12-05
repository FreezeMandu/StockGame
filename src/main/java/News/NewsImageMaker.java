package News;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

// 기사에 붙일 이미지를 고름.
// 1) 이미지 폴더에 "업종_up.jpg" / "업종_down.jpg" (예: 전자_up.jpg) 가 있으면 그걸 씀
// 2) 없으면 "up.jpg" / "down.jpg"
// 3) 그것도 없으면 코드로 그린 배너 (업종 이름 + 상승/하락 화살표)를 씀. 그래서 이미지 파일은 없어도 됨.
// (png, jpeg 도 됨. 상승은 빨강, 하락은 파랑으로 게임 화면과 같은 색)
final class NewsImageMaker {
    private static final int WIDTH = 480;
    private static final int HEIGHT = 160;
    private static final String[] EXTENSIONS = {".jpg", ".jpeg", ".png"};

    private final Path directory;

    NewsImageMaker(Path directory) { this.directory = directory; }

    // label: 업종 이름 (예: "전자", "증시 전반"), up: 호재면 true, detail: 배너에 작게 쓸 글 (예: 종목 이름들)
    BufferedImage make(String label, boolean up, String detail) {
        String dir = up ? "up" : "down";
        BufferedImage found = find(label + "_" + dir);
        if (found == null) found = find(dir);
        return found != null ? found : drawBanner(label, up, detail);
    }

    // 이미지 폴더에서 이름이 같은 파일 찾아 읽기 (대소문자 무시, 못 찾거나 못 읽으면 null)
    private BufferedImage find(String base) {
        if (directory == null || !Files.isDirectory(directory)) return null;
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(directory)) {
            for (Path p : stream) {
                String name = p.getFileName().toString();
                for (String ext : EXTENSIONS) {
                    if (name.equalsIgnoreCase(base + ext)) return ImageIO.read(p.toFile());
                }
            }
        } catch (IOException e) {
            // 못 읽으면 배너로 대신함
        }
        return null;
    }

    // 배너 그리기
    private BufferedImage drawBanner(String label, boolean up, String detail) {
        BufferedImage img = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            Color main = up ? new Color(210, 50, 50) : new Color(40, 100, 210); // 게임 화면의 상승/하락 색
            Color dark = main.darker().darker();
            g.setPaint(new GradientPaint(0, 0, main, WIDTH, HEIGHT, dark));
            g.fillRect(0, 0, WIDTH, HEIGHT);

            // 화살표
            g.setColor(Color.WHITE);
            int cx = 85, cy = HEIGHT / 2;
            Polygon arrow = up
                    ? new Polygon(new int[] {cx, cx + 45, cx - 45}, new int[] {cy - 45, cy + 35, cy + 35}, 3)
                    : new Polygon(new int[] {cx, cx + 45, cx - 45}, new int[] {cy + 45, cy - 35, cy - 35}, 3);
            g.fillPolygon(arrow);

            // 글자
            int x = 165;
            g.setFont(new Font(Font.DIALOG, Font.BOLD, 40));
            g.drawString(fit(g, label, WIDTH - x - 15), x, 78);
            g.setFont(new Font(Font.DIALOG, Font.PLAIN, 20));
            g.drawString(up ? "상승 기대" : "하락 우려", x, 108);
            if (detail != null && !detail.isEmpty()) {
                g.setFont(new Font(Font.DIALOG, Font.PLAIN, 14));
                g.drawString(fit(g, detail, WIDTH - x - 15), x, 134);
            }

            g.setColor(new Color(255, 255, 255, 120));
            g.setStroke(new BasicStroke(2f));
            g.drawRect(1, 1, WIDTH - 3, HEIGHT - 3);
        } finally {
            g.dispose();
        }
        return img;
    }

    // 글이 너무 길면 줄임표(...)로 줄여서 폭에 맞춤
    private static String fit(Graphics2D g, String text, int maxWidth) {
        FontMetrics fm = g.getFontMetrics();
        if (fm.stringWidth(text) <= maxWidth) return text;
        String t = text;
        while (t.length() > 1 && fm.stringWidth(t + "...") > maxWidth) t = t.substring(0, t.length() - 1);
        return t + "...";
    }
}
