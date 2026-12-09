package GUIPack;

import javax.swing.*;
import java.awt.*;

// 직급 창. 거래 화면(GUI)과 같은 모양: 회색 바탕, 연회색 테두리 패널, 기본 버튼, 선택 행은 하늘색.
// 왼쪽 "승진 진행도": 세로 막대 (아래 끝 = 0원, 위 끝 = 승진 목표 금액).
//                   막대는 보유 현금으로 채움.
// 오른쪽 "직급": 사원 -> ... -> 부장 -> CEO. 지난 직급은 회색, 현재 직급은 하늘색 강조.
//               직급마다 받는 강화 자금도 같이 보여줌.
// 열려 있는 동안 게임은 멈춰 있음(Main.Main 의 openRank 에서 처리).
public class RankDialog {

    // GUI 와 같은 색
    private static final Color SELECTED_ROW = new Color(225, 235, 250); // 선택된 종목 행
    private static final Color LINE_BLUE = new Color(45, 110, 220);     // 그래프 선
    private static final Color UP_RED = new Color(210, 50, 50);
    private static final String FINAL_GOAL = "CEO";

    private RankDialog() {}

    /**
     * 직급 창을 띄우고 닫힐 때까지 기다림(모달).
     * @param rankNames 직급 이름들 (사원, 대리, ...)
     * @param rank      현재 직급 번호 (0 = 사원)
     * @param cash      보유 현금
     * @param target    승진 목표 금액
     * @param overMoney 게임 오버 기준 금액 (총 재산이 이 금액 이하가 되면 게임 오버)
     * @param rankFunds 직급별 강화 자금 (rankNames 와 같은 순서). 없으면 null
     */
    public static void show(Window owner, String[] rankNames, int rank, double cash, double target,
                            double overMoney, long[] rankFunds) {
        JDialog dialog = new JDialog(owner, "직급", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        // 위: 제목
        JLabel title = new JLabel("현재 직급 : " + rankNames[rank]);
        title.setFont(new Font("SansSerif", Font.BOLD, 24));
        title.setBorder(BorderFactory.createEmptyBorder(0, 5, 0, 0));
        root.add(title, BorderLayout.NORTH);

        // 가운데: 승진 진행도 / 직급 단계
        JPanel center = new JPanel(new BorderLayout(10, 10));
        center.add(createProgressPanel(cash, target, overMoney), BorderLayout.CENTER);
        center.add(createLadderPanel(rankNames, rank, rankFunds), BorderLayout.EAST);
        root.add(center, BorderLayout.CENTER);

        // 아래: 닫기
        JButton close = new JButton("닫기");
        close.setFont(new Font("SansSerif", Font.BOLD, 16));
        close.setPreferredSize(new Dimension(140, 40));
        close.addActionListener(e -> dialog.dispose());
        JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        south.add(close);
        root.add(south, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.getRootPane().registerKeyboardAction(
                e -> dialog.dispose(),
                KeyStroke.getKeyStroke("ESCAPE"),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.setSize(840, 650);
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }

    // GUI 의 정보 패널과 같은 테두리 + 제목
    private static JPanel titledPanel(String titleText) {
        JPanel panel = new JPanel(new BorderLayout(0, 15));
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color.LIGHT_GRAY),
                BorderFactory.createEmptyBorder(15, 20, 15, 20)));
        JLabel title = new JLabel(titleText);
        title.setFont(new Font("SansSerif", Font.BOLD, 18));
        panel.add(title, BorderLayout.NORTH);
        return panel;
    }

    // 왼쪽: 승진 진행도
    private static JPanel createProgressPanel(double cash, double target, double overMoney) {
        JPanel panel = titledPanel("승진 진행도");
        panel.add(new Gauge(cash, target, overMoney), BorderLayout.CENTER);
        return panel;
    }

    // 오른쪽: 직급 단계. 직급, ▼, 직급, ▼ ... 마지막은 CEO
    private static JPanel createLadderPanel(String[] rankNames, int rank, long[] rankFunds) {
        JPanel panel = titledPanel("직급");
        panel.setPreferredSize(new Dimension(290, 0));

        JPanel list = new JPanel();
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));

        int count = rankNames.length + 1; // 직급들 + CEO
        for (int i = 0; i < count; i++) {
            boolean isFinal = i == rankNames.length;
            String name = isFinal ? FINAL_GOAL : rankNames[i];
            String sub;
            if (isFinal) {
                sub = "게임 클리어";
            } else if (rankFunds != null && i < rankFunds.length) {
                sub = String.format("강화 자금 %,d원", rankFunds[i]);
            } else {
                sub = "";
            }

            JPanel row = new JPanel(new BorderLayout(8, 0));
            row.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(Color.LIGHT_GRAY),
                    BorderFactory.createEmptyBorder(0, 14, 0, 14)));
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));
            row.setPreferredSize(new Dimension(220, 48));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);

            JLabel nameLabel = new JLabel("<html><b style='font-size:13px'>" + name + "</b><br>"
                    + "<span style='font-size:9px'>" + sub + "</span></html>");
            nameLabel.setFont(new Font("SansSerif", Font.PLAIN, 13));
            JLabel stateLabel = new JLabel();
            stateLabel.setFont(new Font("SansSerif", Font.PLAIN, 13));

            if (i < rank) {                // 지난 직급
                nameLabel.setForeground(Color.GRAY);
                stateLabel.setText("완료");
                stateLabel.setForeground(Color.GRAY);
            } else if (i == rank) {        // 현재 직급
                row.setOpaque(true);
                row.setBackground(SELECTED_ROW);
                stateLabel.setText("현재");
                stateLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
                stateLabel.setForeground(LINE_BLUE);
            }

            row.add(nameLabel, BorderLayout.WEST);
            row.add(stateLabel, BorderLayout.EAST);
            list.add(row);

            if (i < count - 1) {
                JLabel arrow = new JLabel("▼", SwingConstants.CENTER);
                arrow.setFont(new Font("SansSerif", Font.PLAIN, 11));
                arrow.setForeground(Color.GRAY);
                arrow.setAlignmentX(Component.LEFT_ALIGNMENT);
                arrow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 20));
                arrow.setPreferredSize(new Dimension(220, 20));
                list.add(arrow);
            }
        }

        panel.add(list, BorderLayout.CENTER);
        return panel;
    }

    // 세로 막대 + 금액 글씨 (Graph 와 같은 흰 바탕, 연회색 테두리, 파란색)
    private static final class Gauge extends JComponent {
        private final double cash;
        private final double target;
        private final double overMoney;

        Gauge(double cash, double target, double overMoney) {
            this.cash = cash;
            this.target = target;
            this.overMoney = overMoney;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int barX = 0, barW = 90, top = 8, bottom = getHeight() - 8;
            int barH = bottom - top;
            double ratio = target <= 0 ? 0 : Math.max(0, Math.min(1, cash / target));
            int fillH = (int) Math.round(barH * ratio);
            int fillTop = bottom - fillH;

            // 막대
            g2.setColor(Color.WHITE);
            g2.fillRect(barX, top, barW, barH);
            g2.setColor(LINE_BLUE);
            g2.fillRect(barX, fillTop, barW, fillH);
            g2.setColor(Color.LIGHT_GRAY);
            g2.drawRect(barX, top, barW, barH);

            int textX = barX + barW + 25;
            double remain = Math.max(0, target - cash);

            // 위 끝: 승진 목표
            g2.setColor(Color.DARK_GRAY);
            g2.setFont(new Font("SansSerif", Font.BOLD, 15));
            g2.drawString(String.format("승진 목표 금액 : %,.0f원", target), textX, top + 12);
            g2.setFont(new Font("SansSerif", Font.PLAIN, 14));
            if (remain > 0) {
                g2.drawString(String.format("직급 상승까지 필요한 자금 : %,.0f원", remain), textX, top + 36);
            } else {
                g2.setColor(UP_RED);
                g2.drawString("승진 목표 달성!", textX, top + 36);
            }

            // 게임 오버 기준선 (빨간 점선)
            if (target > 0 && overMoney > 0) {
                double overRatio = Math.min(1, overMoney / target);
                int overY = bottom - (int) Math.round(barH * overRatio);
                g2.setColor(Color.WHITE); // 파란 막대 위에서도 보이게 흰 줄을 먼저 깔고
                g2.setStroke(new BasicStroke(5f));
                g2.drawLine(barX, overY, barX + barW, overY);
                g2.setColor(UP_RED);      // 그 위에 빨간 선
                g2.setStroke(new BasicStroke(3f));
                g2.drawLine(barX, overY, barX + barW + 12, overY);
                g2.setStroke(new BasicStroke(1f));
                g2.setFont(new Font("SansSerif", Font.BOLD, 13));
                g2.drawString(String.format("게임 오버 기준 : %,.0f원", overMoney), textX, overY + 5);
                g2.setFont(new Font("SansSerif", Font.PLAIN, 12));
                g2.drawString("(총 재산이 이 금액 이하가 되면 게임 오버)", textX, overY + 22);
            }

            // 막대가 찬 높이: 보유 현금
            int markY = Math.max(top + 70, Math.min(bottom - 35, fillTop));
            g2.setColor(Color.GRAY);
            g2.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[] {4f, 4f}, 0f));
            g2.drawLine(barX + barW, fillTop, textX - 6, markY - 5);
            g2.setColor(LINE_BLUE);
            g2.setFont(new Font("SansSerif", Font.BOLD, 15));
            g2.drawString(String.format("보유 현금 %,.0f원 (%.0f%%)", cash, ratio * 100), textX, markY);

            g2.dispose();
        }
    }
}
