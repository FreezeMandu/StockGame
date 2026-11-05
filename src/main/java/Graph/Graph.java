//package stockgame.Graph;

package Graph;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class Graph extends JPanel {

    // Main에서 전달받을 그래프 데이터
    private String stockName = "";
    private double currentPrice = 0;
    private List<Double> priceHistory = new ArrayList<>();

    // 생성자
    public Graph() {
        setBackground(Color.WHITE);
        setBorder(BorderFactory.createLineBorder(Color.LIGHT_GRAY));
    }

    // Main으로부터 그래프 데이터 전달받기
    public void setData(String name, double price, List<Double> history) {
        stockName = name;
        currentPrice = price;

        // 기존 기록을 복사해서 저장
        priceHistory = new ArrayList<>(history);

        // 그래프 다시 그리기
        repaint();
    }

    // 실제 그래프 그리기
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        if (priceHistory.size() < 2) {
            return;
        }

        Graphics2D g2 = (Graphics2D) g.create();

        try {
            // 선과 도형의 가장자리 부드럽게 처리
            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            List<Double> history = priceHistory;

            // 그래프 여백
            int left = 70;
            int right = 25;
            int top = 60;
            int bottom = 60;

            // 그래프 너비와 높이
            int width = getWidth() - left - right;
            int height = getHeight() - top - bottom;

            if (width <= 0 || height <= 0) {
                return;
            }

            // 기록 중 최저가와 최고가
            double min = history.stream()
                    .min(Double::compareTo)
                    .orElse(currentPrice);

            double max = history.stream()
                    .max(Double::compareTo)
                    .orElse(currentPrice);

            // 그래프 위아래 여백
            double padding = Math.max((max - min) * 0.10, 100.0);
            min -= padding;
            max += padding;

            // 그래프 제목
            g2.setFont(new Font("SansSerif", Font.BOLD, 18));
            g2.setColor(Color.DARK_GRAY);

            g2.drawString(
                    stockName + " 주가 변동",
                    left,
                    32
            );

            // 격자 및 가격 눈금
            g2.setFont(new Font("SansSerif", Font.PLAIN, 11));

            for (int i = 0; i <= 4; i++) {

                int y = top + height * i / 4;

                // 격자선
                g2.setColor(new Color(230, 230, 230));
                g2.drawLine(left, y, left + width, y);

                // 가격 눈금
                double value = max - (max - min) * i / 4.0;

                g2.setColor(Color.GRAY);
                g2.drawString(
                        String.format("%,.0f", value),
                        8,
                        y + 4
                );
            }

            // 그래프 외곽선
            g2.setColor(new Color(180, 180, 180));
            g2.drawRect(left, top, width, height);

            // 주가 선
            g2.setColor(new Color(45, 110, 220));
            g2.setStroke(new BasicStroke(2.5f));

            for (int i = 1; i < history.size(); i++) {

                double value1 = history.get(i - 1);
                double value2 = history.get(i);

                // 각 가격의 X좌표
                int x1 = left + (i - 1) * width
                        / (history.size() - 1);

                int x2 = left + i * width
                        / (history.size() - 1);

                // 각 가격의 Y좌표
                int y1 = top + (int)
                        ((max - value1) / (max - min) * height);

                int y2 = top + (int)
                        ((max - value2) / (max - min) * height);

                // 두 가격을 선으로 연결
                g2.drawLine(x1, y1, x2, y2);
            }

            // 현재 가격 표시
            g2.setColor(Color.DARK_GRAY);
            g2.setFont(new Font("SansSerif", Font.BOLD, 14));

            g2.drawString(
                    "현재가 : " + String.format("%,.0f원", currentPrice),
                    left,
                    getHeight() - 20
            );

            // 가격 기록 개수 표시
            g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
            g2.setColor(Color.GRAY);

            g2.drawString(
                    "최근 변동 " + history.size() + "회",
                    getWidth() - 90,
                    getHeight() - 20
            );

        } finally {
            g2.dispose();
        }
    }
}

