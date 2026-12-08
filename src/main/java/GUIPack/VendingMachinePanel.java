package GUIPack;

import javax.swing.*;
import java.awt.*;
import java.util.function.Consumer;

import Item.ItemInventory;
import Item.ItemType;
import Store.StatShop;

// 상점 안의 아이템 뽑기 화면 (자판기). 스탯 강화와 같은 강화 자금을 씀.
// 구매 버튼을 누르면 아직 안 나온 아이템 중 하나를 랜덤으로 줌. 다 뽑으면 더 이상 뽑을 수 없음.
public class VendingMachinePanel extends JPanel {

    private static final int MACHINE_SIZE = 300;  // 자판기 그림 크기(px)
    private static final int RESULT_WIDTH = 420;  // 뽑은 아이템 칸 폭(px)
    private static final int RESULT_HEIGHT = 260; // 뽑은 아이템 칸 높이(px)

    private final ItemInventory inventory;
    private final StatShop funds;
    private final Consumer<ItemType> onItemGained;  // 뽑은 아이템 효과 적용 (유지 아이템 등)
    private final Consumer<String> showMessage;     // 상점 아래 안내 문구
    private final Runnable onFundsChanged;          // 상점 위 강화 자금 표시 갱신

    private final JLabel machineLabel;
    private final JLabel remainLabel = new JLabel();
    private final JButton buyButton = new JButton();
    private final JLabel resultIcon = new JLabel();
    // 설명 칸: 실제 칸 폭에 맞춰 글자가 아래로 줄바꿈됨 (글꼴이 커져도 오른쪽이 잘리지 않음)
    private final JEditorPane resultText = new JEditorPane("text/html", "");
    private Timer shakeTimer;

    public VendingMachinePanel(ItemInventory inventory, StatShop funds, Consumer<ItemType> onItemGained,
                               Consumer<String> showMessage, Runnable onFundsChanged) {
        this.inventory = inventory;
        this.funds = funds;
        this.onItemGained = onItemGained;
        this.showMessage = showMessage;
        this.onFundsChanged = onFundsChanged;

        setLayout(new BorderLayout(20, 0));
        setBorder(BorderFactory.createEmptyBorder(10, 0, 10, 0));

        // 왼쪽: 자판기 그림
        Image machine = ItemBar.loadImage("vending_machine")
                .getScaledInstance(MACHINE_SIZE, MACHINE_SIZE, Image.SCALE_SMOOTH);
        machineLabel = new JLabel(new ImageIcon(machine));
        machineLabel.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 6));
        add(machineLabel, BorderLayout.WEST);

        // 오른쪽: 가격, 남은 수, 뽑기 버튼, 결과
        JPanel right = new JPanel();
        right.setLayout(new BoxLayout(right, BoxLayout.Y_AXIS));

        JLabel priceLabel = new JLabel(String.format("1회 %,d원 (강화 자금)", ItemInventory.GACHA_PRICE));
        priceLabel.setFont(new Font("SansSerif", Font.BOLD, 16));
        remainLabel.setFont(new Font("SansSerif", Font.PLAIN, 13));
        remainLabel.setForeground(Color.DARK_GRAY);

        buyButton.setFont(new Font("SansSerif", Font.BOLD, 16));
        buyButton.setMaximumSize(new Dimension(220, 44));
        buyButton.addActionListener(e -> buy());

        resultIcon.setPreferredSize(new Dimension(96, 96));
        resultIcon.setHorizontalAlignment(SwingConstants.CENTER);
        resultText.setEditable(false);
        resultText.setFocusable(false);
        resultText.setOpaque(false);
        resultText.setBorder(BorderFactory.createEmptyBorder());
        resultText.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE); // 아래 글꼴을 HTML 에도 적용
        resultText.setFont(new Font("SansSerif", Font.PLAIN, 13));
        JPanel result = new JPanel(new BorderLayout(10, 0));
        result.setBorder(BorderFactory.createTitledBorder("뽑은 아이템"));
        result.add(resultIcon, BorderLayout.WEST);
        result.add(resultText, BorderLayout.CENTER);
        // 설명이 길어도 잘리지 않게 넉넉히: 글자는 오른쪽 칸 폭에 맞춰 아래로 줄바꿈됨
        result.setPreferredSize(new Dimension(RESULT_WIDTH, RESULT_HEIGHT));
        result.setMaximumSize(new Dimension(Integer.MAX_VALUE, RESULT_HEIGHT));

        for (JComponent c : new JComponent[] { priceLabel, remainLabel, buyButton, result }) {
            c.setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        right.add(Box.createVerticalStrut(20));
        right.add(priceLabel);
        right.add(Box.createVerticalStrut(6));
        right.add(remainLabel);
        right.add(Box.createVerticalStrut(18));
        right.add(buyButton);
        right.add(Box.createVerticalStrut(18));
        right.add(result);
        right.add(Box.createVerticalGlue());
        add(right, BorderLayout.CENTER);

        showResult(null);
        refresh();
    }

    // 남은 아이템 수와 버튼 상태 갱신
    public void refresh() {
        int remain = inventory.getDrawPool().size();
        remainLabel.setText("아직 안 나온 아이템 : " + remain + "개");
        if (remain == 0) {
            buyButton.setText("모든 아이템을 뽑았습니다");
            buyButton.setEnabled(false);
        } else {
            buyButton.setText("뽑기");
            buyButton.setEnabled(shakeTimer == null || !shakeTimer.isRunning());
        }
    }

    private void buy() {
        if (!inventory.canDraw()) {
            showMessage.accept("더 이상 뽑을 아이템이 없습니다.");
            refresh();
            return;
        }
        if (funds.getFunds() < ItemInventory.GACHA_PRICE) {
            showMessage.accept("강화 자금이 부족합니다. 승진하면 강화 자금을 받습니다.");
            return;
        }
        funds.spendFunds(ItemInventory.GACHA_PRICE);
        ItemType item = inventory.draw();
        onFundsChanged.run();
        onItemGained.accept(item);
        showMessage.accept(" ");

        // 자판기를 잠깐 흔든 뒤 결과 공개
        buyButton.setEnabled(false);
        showResult(null);
        resultText.setText("<html><b>덜컹덜컹...</b></html>");
        final int[] frame = { 0 };
        shakeTimer = new Timer(45, ev -> {
            frame[0]++;
            int dx = (frame[0] % 2 == 0) ? 0 : 12;
            machineLabel.setBorder(BorderFactory.createEmptyBorder(0, dx, 0, 12 - dx));
            if (frame[0] >= 14) {
                ((Timer) ev.getSource()).stop();
                machineLabel.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 6));
                showResult(item);
                showMessage.accept(item.getTitle() + " 획득!");
                refresh();
            }
        });
        shakeTimer.start();
    }

    // 결과 칸에 아이템 표시 (null 이면 안내 문구)
    private void showResult(ItemType item) {
        if (item == null) {
            resultIcon.setIcon(null);
            resultText.setText("<html><span style='color:#777777'>뽑기 버튼을 누르면<br>아이템이 나옵니다.</span></html>");
            return;
        }
        resultIcon.setIcon(new ImageIcon(ItemBar.loadImage(item.getImageKey())
                .getScaledInstance(88, 88, Image.SCALE_SMOOTH)));
        resultText.setText("<html><body><b style='font-size:13px'>" + item.getTitle() + "</b><br>"
                + "<i style='color:#555555'>" + item.getDescription() + "</i><br><br>"
                + item.getEffect() + "</body></html>");
    }
}
