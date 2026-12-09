//package stockgame.GUI;

package GUIPack;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import Item.ItemType;

public class GUI extends JPanel {

    // 화면에서 사용하는 컴포넌트
	private JButton rankButton; // 현재 직급 표시 + 누르면 직급 창
    private JLabel selectedNameLabel;
    private JLabel priceLabel;
    private JLabel changeLabel;
    private JLabel holdingLabel;
    private JLabel averagePriceLabel;
    private JLabel assetLabel;
    private JLabel targetLabel;
    // 오른쪽 위 남은 시간 표시
    private JLabel earningsTimeLabel;
    private JLabel rateTimeLabel;
    private JPanel stockListPanel;
    private int selectedIndex = 0;
    private ActionListener stockSelection;    

    // Graph.java 사용
    private Graph.Graph graphPanel;
    // 그래프 자리 (그래프 / 소주 효과 중 가림막)
    private JPanel chartCards;
    private CardLayout chartLayout;
    // 소주 효과 중: 그래프와 가격이 보이지 않음
    private boolean blind = false;
    // 보유 아이템 칸 (오른쪽 아래)
    private ItemBar itemBar;
    // 10주, 100주 매수/매도 버튼 (독수리 타법 아이템이 있으면 막음)
    private final java.util.List<JButton> bulkTradeButtons = new java.util.ArrayList<>();

    // 생성자
    public GUI(
            List<String> stockNames,
            ActionListener stockSelection,
            IntConsumer buyAction,
            IntConsumer sellAction,
            Runnable shopAction,
            Consumer<ItemType> itemUseAction,
            Runnable rankAction
    ) {
        this.stockSelection = stockSelection;
        setLayout(new BorderLayout(10, 10));

        // 화면 패널 생성
        itemBar = new ItemBar(itemUseAction);
        createTopPanel(rankAction);
        createLeftPanel(buyAction, sellAction);
        createChartPanel();
        createRightPanel(shopAction);
    }

    // 보유 아이템 칸
    public ItemBar getItemBar() {
        return itemBar;
    }

    // 10주, 100주 매수/매도 버튼 사용 가능 여부 (독수리 타법)
    public void setBulkTradeEnabled(boolean enabled) {
        for (JButton button : bulkTradeButtons) {
            button.setEnabled(enabled);
        }
    }

    // 소주 효과: 그래프와 가격을 가림
    public void setBlind(boolean blind) {
        if (this.blind == blind) {
            return;
        }
        this.blind = blind;
        chartLayout.show(chartCards, blind ? "blind" : "graph");
    }

    public boolean isBlind() {
        return blind;
    }

    // 상단 패널
    private void createTopPanel(Runnable rankAction) {
        JPanel topPanel = new JPanel(new BorderLayout(10, 10));
        topPanel.setBorder(
                BorderFactory.createEmptyBorder(10, 15, 0, 15)
        );

        // 현재 직급 버튼. 누르면 직급 창(승진까지 남은 금액, 직급 단계)을 띄움
        // 오른쪽 아래 상점 버튼과 같은 기본 버튼 모양
        rankButton = new JButton("현재 직급 : -");
        rankButton.setFont(new Font("SansSerif", Font.BOLD, 20));
        rankButton.setFocusPainted(false);
        rankButton.setPreferredSize(new Dimension(260, 44));
        rankButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        rankButton.setToolTipText("눌러서 직급 현황 보기");
        rankButton.addActionListener(e -> rankAction.run());

        // 버튼이 위아래로 늘어나지 않게 감쌈 (오른쪽 남은 시간 2줄과 높이 맞춤)
        JPanel rankWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        rankWrap.add(rankButton);
        topPanel.add(rankWrap, BorderLayout.WEST);

        // 오른쪽 위: 실적 발표 / 금리 변동까지 남은 시간
        earningsTimeLabel = new JLabel();
        rateTimeLabel = new JLabel();
        JPanel timePanel = new JPanel(new GridLayout(2, 1, 0, 2));
        for (JLabel label : new JLabel[] { earningsTimeLabel, rateTimeLabel }) {
            label.setFont(new Font("SansSerif", Font.BOLD, 14));
            label.setHorizontalAlignment(SwingConstants.RIGHT);
            timePanel.add(label);
        }
        topPanel.add(timePanel, BorderLayout.EAST);
        updateCountdown(-1, -1, false);

        add(topPanel, BorderLayout.NORTH);
    }

    // 남은 시간 갱신. 남은 시간이 음수면 아직 정해지지 않은 것으로 보고 --:-- 표시.
    // rateAnnouncing 이 true 면 금리 발표 창이 떠 있는 중이므로 "발표 중" 표시.
    public void updateCountdown(long earningsMillis, long rateMillis, boolean rateAnnouncing) {
        earningsTimeLabel.setText("실적 발표까지 남은 시간 : " + formatTime(earningsMillis));
        rateTimeLabel.setText("금리 변동까지 남은 시간 : " + (rateAnnouncing ? "발표 중" : formatTime(rateMillis)));
    }

    // 밀리초 -> mm:ss (초 단위 올림. 0.5초 남았으면 00:01)
    private static String formatTime(long millis) {
        if (millis < 0) return "--:--";
        long seconds = (millis + 999) / 1000;
        return String.format("%02d:%02d", seconds / 60, seconds % 60);
    }

    // 좌측 패널
    private void createLeftPanel(
            IntConsumer buyAction,
            IntConsumer sellAction
    ) {
        JPanel infoPanel = new JPanel();

        infoPanel.setLayout(
                new BoxLayout(infoPanel, BoxLayout.Y_AXIS)
        );

        infoPanel.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(Color.LIGHT_GRAY),
                        BorderFactory.createEmptyBorder(20, 20, 20, 20)
                )
        );

        infoPanel.setPreferredSize(new Dimension(250, 0));

        JLabel infoTitle = new JLabel("현재 종목");
        infoTitle.setFont(new Font("SansSerif", Font.BOLD, 18));
        infoTitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        selectedNameLabel = new JLabel();
        selectedNameLabel.setFont(new Font("SansSerif", Font.BOLD, 20));
        selectedNameLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        priceLabel = new JLabel();
        priceLabel.setFont(new Font("SansSerif", Font.BOLD, 28));
        priceLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        changeLabel = new JLabel();
        changeLabel.setFont(new Font("SansSerif", Font.BOLD, 18));
        changeLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        holdingLabel = new JLabel();
        holdingLabel.setFont(new Font("SansSerif", Font.PLAIN, 14));
        holdingLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        averagePriceLabel = new JLabel();
        averagePriceLabel.setFont(new Font("SansSerif", Font.PLAIN, 14));
        averagePriceLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        // 매수 및 매도 버튼
        JPanel tradePanel = new JPanel(
                new GridLayout(2, 3, 5, 5)
        );

        tradePanel.setMaximumSize(new Dimension(220, 80));
        tradePanel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JButton buy1 = new JButton("+1");
        JButton buy10 = new JButton("+10");
        JButton buy100 = new JButton("+100");
        JButton sell1 = new JButton("-1");
        JButton sell10 = new JButton("-10");
        JButton sell100 = new JButton("-100");

        // 버튼을 누르면 Main의 매수·매도 메서드 실행
        buy1.addActionListener(e -> buyAction.accept(1));
        buy10.addActionListener(e -> buyAction.accept(10));
        buy100.addActionListener(e -> buyAction.accept(100));
        sell1.addActionListener(e -> sellAction.accept(1));
        sell10.addActionListener(e -> sellAction.accept(10));
        sell100.addActionListener(e -> sellAction.accept(100));
        bulkTradeButtons.add(buy10);
        bulkTradeButtons.add(buy100);
        bulkTradeButtons.add(sell10);
        bulkTradeButtons.add(sell100);

        tradePanel.add(buy1);
        tradePanel.add(buy10);
        tradePanel.add(buy100);
        tradePanel.add(sell1);
        tradePanel.add(sell10);
        tradePanel.add(sell100);

        // 좌측 패널에 컴포넌트 배치
        infoPanel.add(infoTitle);
        infoPanel.add(Box.createVerticalStrut(25));

        infoPanel.add(selectedNameLabel);
        infoPanel.add(Box.createVerticalStrut(20));

        infoPanel.add(priceLabel);
        infoPanel.add(Box.createVerticalStrut(15));

        infoPanel.add(changeLabel);
        infoPanel.add(Box.createVerticalStrut(15));

        infoPanel.add(holdingLabel);
        infoPanel.add(Box.createVerticalStrut(5));

        infoPanel.add(averagePriceLabel);
        infoPanel.add(Box.createVerticalStrut(15));

        infoPanel.add(tradePanel);

        // 남은 공간을 채워 자산 정보를 아래쪽에 배치
        infoPanel.add(Box.createVerticalGlue());

        // 승진 목표 금액 표시
        targetLabel = new JLabel();
        targetLabel.setFont(new Font("SansSerif", Font.BOLD, 15));
        targetLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        // 현재 자산 정보
        assetLabel = new JLabel();
        assetLabel.setFont(new Font("SansSerif", Font.BOLD, 15));
        assetLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        // 승진 목표 금액 구분선
        infoPanel.add(targetLabel);
        infoPanel.add(Box.createVerticalStrut(15));

        // 구분선과 자산 정보
        infoPanel.add(new JSeparator());
        infoPanel.add(Box.createVerticalStrut(15));
        infoPanel.add(assetLabel);

        add(infoPanel, BorderLayout.WEST);
    }

    // 중앙 그래프 패널
    private void createChartPanel() {
        // Graph.java의 객체 생성
        graphPanel = new Graph.Graph(); // stockgame.Graph.Graph();

        // 소주 효과 중에는 그래프 자리를 아예 비움 (그래프가 보이지 않음)
        JPanel blindPanel = new JPanel();
        chartLayout = new CardLayout();
        chartCards = new JPanel(chartLayout);
        chartCards.add(graphPanel, "graph");
        chartCards.add(blindPanel, "blind");
        add(chartCards, BorderLayout.CENTER);
    }

    // 우측 패널
    private void createRightPanel(Runnable shopAction) {
        stockListPanel = new JPanel();
        stockListPanel.setLayout(
                new BoxLayout(stockListPanel, BoxLayout.Y_AXIS)
        );
        stockListPanel.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(Color.LIGHT_GRAY),
                        BorderFactory.createEmptyBorder(15, 15, 15, 15)
                )
        );

        // 종목 목록(위) + 상점 버튼(오른쪽 아래)
        // 목록은 주기적으로 다시 그려지므로, 버튼은 별도 패널에 두어 영향을 받지 않게 함
        JButton shopButton = new JButton("상점");
        shopButton.setFont(new Font("SansSerif", Font.BOLD, 16));
        shopButton.setPreferredSize(new Dimension(0, 44));
        shopButton.addActionListener(e -> shopAction.run());

        // 아래쪽: 보유 아이템 칸 + 상점 버튼
        JPanel bottomPanel = new JPanel(new BorderLayout(0, 8));
        bottomPanel.add(itemBar, BorderLayout.CENTER);
        bottomPanel.add(shopButton, BorderLayout.SOUTH);

        JPanel rightPanel = new JPanel(new BorderLayout(0, 8));
        rightPanel.setPreferredSize(new Dimension(300, 0));
        rightPanel.add(stockListPanel, BorderLayout.CENTER);
        rightPanel.add(bottomPanel, BorderLayout.SOUTH);
        add(rightPanel, BorderLayout.EAST);
    }

    // 선택 종목 정보 갱신
    public void updateInformation(
            String name,
            String rank,
            double price,
            double change,
            int shares,
            double averagePrice,
            double money,
            double totalAsset

    ) {
    	rankButton.setText("현재 직급 : " + rank + "  ▶");
        selectedNameLabel.setText(name);

        priceLabel.setText(
                blind ? "??? 원" : String.format("%,.0f 원", price)
        );

        // 등락률에 따라 색상 변경 (소주 효과 중에는 가림)
        if (blind) {
            changeLabel.setText("???");
            changeLabel.setForeground(Color.GRAY);
        } else if (change > 0.0001) {
            changeLabel.setText(
                    String.format("▲ +%.2f%%", change)
            );
            changeLabel.setForeground(new Color(210, 50, 50));
        } else if (change < -0.0001) {
            changeLabel.setText(
                    String.format("▼ %.2f%%", change)
            );
            changeLabel.setForeground(new Color(40, 100, 210));
        } else {
            changeLabel.setText("－ 0.00%");
            changeLabel.setForeground(Color.GRAY);
        }

        holdingLabel.setText("보유 수량 : " + shares + "주");
        averagePriceLabel.setText(
                "1주 평균 : " + String.format("%,.0f원", averagePrice)
        );
        assetLabel.setText(
                "<html>보유 현금 : "
                        + String.format("%,.0f", money) + "원"
                        + "<br><br>총 재산 : "
                        + (blind ? "???" : String.format("%,.0f", totalAsset)) + "원</html>"
        );
    }
    
    // 승진 목표 금액 갱신
    public void updatePromotionTarget(double targetMoney) {
        targetLabel.setText(
            "<html>승진 목표 금액<br>"
            + String.format("%,.0f원", targetMoney) + "</html>"
        );
    }
    
    // 전체 종목 목록 갱신
    public void updateStockList(List<StockView> stocks) {
        stockListPanel.removeAll();

        JLabel title = new JLabel("전체 종목");
        title.setFont(new Font("SansSerif", Font.BOLD, 18));
        title.setAlignmentX(Component.LEFT_ALIGNMENT);

        stockListPanel.add(title);
        stockListPanel.add(Box.createVerticalStrut(15));

        for (int i = 0; i < stocks.size(); i++) {
            final int index = i;
            StockView stock = stocks.get(i);

            JPanel row = new JPanel(new BorderLayout(8, 0));

            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
            row.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 6));
            row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            JLabel nameLabel = new JLabel(stock.name);
            JLabel priceLabel = new JLabel(
                    blind ? "???원" : String.format("%,.0f원", stock.price)
            );
            JLabel rateLabel = new JLabel(
                    blind ? "???" : String.format("%+.2f%%", stock.changeRate)
            );
            nameLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
            priceLabel.setFont(new Font("SansSerif", Font.PLAIN, 13));
            rateLabel.setFont(new Font("SansSerif", Font.BOLD, 13));

            if (blind) {
                rateLabel.setForeground(Color.GRAY);
            } else if (stock.changeRate > 0.0001) {
                rateLabel.setForeground(new Color(210, 50, 50));
            } else if (stock.changeRate < -0.0001) {
                rateLabel.setForeground(new Color(40, 100, 210));
            } else {
                rateLabel.setForeground(Color.GRAY);
            }
            if (index == selectedIndex) {
                row.setOpaque(true);
                row.setBackground(new Color(225, 235, 250));
            } else {
                row.setOpaque(false);
            }
 
            // 행을 누르면 해당 종목 선택
            row.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mousePressed(java.awt.event.MouseEvent e) {
                    selectedIndex = index;
                    
                    stockSelection.actionPerformed(
                            new ActionEvent(GUI.this,
                                    ActionEvent.ACTION_PERFORMED,
                                    "stockSelected")
                    );
                }
            });

            row.add(nameLabel, BorderLayout.WEST);
            row.add(priceLabel, BorderLayout.CENTER);
            row.add(rateLabel, BorderLayout.EAST);
            stockListPanel.add(row);
            stockListPanel.add(Box.createVerticalStrut(4));
        }
        stockListPanel.revalidate();
        stockListPanel.repaint();
    }

    // 그래프 데이터 전달
    public void updateGraph(
            String name,
            double price,
            List<Double> history
    ) {
        graphPanel.setData(name, price, history);
    }

    // 현재 선택된 종목 번호 반환
    public int getSelectedStockIndex() {
        return selectedIndex;
    }

    // 일시정지 메뉴 표시
    public void showPauseMenu(
            java.awt.Window owner,
            Runnable resumeAction,  
            Runnable menuAction
    ) {
        JDialog dialog = new JDialog(
                owner,
                "게임 일시정지",
                java.awt.Dialog.ModalityType.APPLICATION_MODAL
        );

        dialog.setSize(350, 280);
        dialog.setLocationRelativeTo(owner);
        dialog.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);

        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(
                BorderFactory.createEmptyBorder(30, 35, 30, 35)
        );

        JLabel title = new JLabel("PAUSE MENU");
        title.setFont(title.getFont().deriveFont(
                java.awt.Font.BOLD, 28f
        ));
        title.setAlignmentX(Component.CENTER_ALIGNMENT);

        JButton resumeButton = new JButton("계속하기");
        JButton menuButton = new JButton("메인 메뉴로 나가기&저장");

        resumeButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        menuButton.setAlignmentX(Component.CENTER_ALIGNMENT);

        resumeButton.setMaximumSize(new Dimension(240, 40));
        menuButton.setMaximumSize(new Dimension(240, 40));

        // 계속하기
        resumeButton.addActionListener(e -> {
            dialog.dispose();
            resumeAction.run();
        });

        // 메인 메뉴로 이동
        menuButton.addActionListener(e -> {
            dialog.dispose();
            menuAction.run();
        });

        // 창 닫기 버튼을 눌러도 게임 재개
        dialog.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                dialog.dispose();
                resumeAction.run();
            }
        });

        panel.add(title);
        panel.add(Box.createVerticalStrut(35));
        panel.add(resumeButton);
        panel.add(Box.createVerticalStrut(15));
        panel.add(menuButton);

        dialog.setContentPane(panel);
        dialog.setVisible(true);
    }

    // 전체 종목 목록에 전달할 데이터 클래스
    public static class StockView {
        String name;
        double price;
        double changeRate;
        public StockView(
                String name,
                double price,
                double changeRate
        ) {
            this.name = name;
            this.price = price;
            this.changeRate = changeRate;
        }
    }
}
