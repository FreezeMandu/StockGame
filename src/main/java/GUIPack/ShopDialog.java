package GUIPack;

import javax.swing.*;
import java.awt.*;

import java.util.function.Consumer;

import Item.ItemInventory;
import Item.ItemType;
import Store.StatShop;

// 상점 창. 열려 있는 동안 게임은 멈춰 있음(Main.Main 에서 처리). 닫으면 호출한 쪽에서 게임을 이어감.
// 화면 2개: 스탯 강화 / 아이템 뽑기(자판기). 아래 버튼으로 오감.
// 강화와 뽑기 모두 주식 거래 현금이 아니라 직급별로 받는 "강화 자금"으로 함.
public class ShopDialog {

    private final JDialog dialog;
    private final StatShop shop;
    private final Runnable onChange;          // 구매 후 메인 화면 갱신

    private final JLabel moneyLabel = new JLabel();
    private final JLabel messageLabel = new JLabel(" ");
    private final JPanel listPanel = new JPanel();
    private final JLabel titleLabel = new JLabel();
    private final JLabel subtitleLabel = new JLabel();
    private final CardLayout cards = new CardLayout();
    private final JPanel cardPanel = new JPanel(cards);
    private final JButton switchButton = new JButton();
    private final VendingMachinePanel vendingPanel;
    private boolean showingVending = false;

    private static final String STATS_SUBTITLE =
            "스탯마다 최대 " + StatShop.MAX_LEVEL + "번까지 강화할 수 있습니다. 강화 자금은 주식 거래 돈과 별개입니다.";
    private static final String VENDING_SUBTITLE =
            "아직 안 나온 아이템 중 하나가 랜덤으로 나옵니다. 같은 아이템은 다시 나오지 않습니다.";

    private ShopDialog(Window owner, StatShop shop, ItemInventory inventory,
                       Consumer<ItemType> onItemGained, Runnable onChange) {
        this.shop = shop;
        this.onChange = onChange;

        dialog = new JDialog(owner, "상점", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(BorderFactory.createEmptyBorder(20, 25, 20, 25));

        JLabel title = titleLabel;
        title.setFont(new Font("SansSerif", Font.BOLD, 24));
        JLabel subtitle = subtitleLabel;
        subtitle.setFont(new Font("SansSerif", Font.PLAIN, 13));
        subtitle.setForeground(Color.DARK_GRAY);
        moneyLabel.setFont(new Font("SansSerif", Font.BOLD, 15));

        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        moneyLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        top.add(title);
        top.add(Box.createVerticalStrut(4));
        top.add(subtitle);
        top.add(Box.createVerticalStrut(8));
        top.add(moneyLabel);
        top.add(Box.createVerticalStrut(10));
        top.add(new JSeparator());
        root.add(top, BorderLayout.NORTH);

        listPanel.setLayout(new BoxLayout(listPanel, BoxLayout.Y_AXIS));
        // 아이템 뽑기 화면 (강화 자금을 같이 씀)
        vendingPanel = new VendingMachinePanel(
                inventory,
                shop,
                item -> {
                    onItemGained.accept(item);
                    onChange.run();
                },
                text -> messageLabel.setText(text),
                () -> moneyLabel.setText(String.format("강화 자금 : %,d원", shop.getFunds())));
        cardPanel.add(listPanel, "stats");
        cardPanel.add(vendingPanel, "vending");
        root.add(cardPanel, BorderLayout.CENTER);

        messageLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
        JButton close = new JButton("닫기");
        close.addActionListener(e -> dialog.dispose());
        // 스탯 강화 <-> 아이템 뽑기 화면 이동
        switchButton.setFont(new Font("SansSerif", Font.BOLD, 13));
        switchButton.addActionListener(e -> showScreen(!showingVending));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.add(switchButton);
        buttons.add(close);
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(messageLabel, BorderLayout.CENTER);
        bottom.add(buttons, BorderLayout.EAST);
        root.add(bottom, BorderLayout.SOUTH);
        showScreen(false);

        dialog.setContentPane(root);
        dialog.getRootPane().registerKeyboardAction(
                e -> dialog.dispose(),
                KeyStroke.getKeyStroke("ESCAPE"),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        // 관리자 모드(테스트용): F1 을 누르면 강화 자금이 9999999999999999원
        dialog.getRootPane().registerKeyboardAction(
                e -> {
                    shop.setAdminFunds();
                    moneyLabel.setText(String.format("강화 자금 : %,d원", shop.getFunds()));
                    messageLabel.setText("관리자 모드: 강화 자금을 채웠습니다.");
                    vendingPanel.refresh();
                    if (!showingVending) refresh();
                },
                KeyStroke.getKeyStroke("F1"),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        refresh();
        // 내용 크기에 맞춘 뒤 위아래로 여유를 조금 더 줌 (폰트에 따라 아래가 잘리지 않도록)
        dialog.pack();
        dialog.setSize(Math.max(620, dialog.getWidth()), dialog.getHeight() + 40);
        dialog.setLocationRelativeTo(owner);
    }

    // 상점 창을 열고, 닫힐 때까지 기다림(모달)
    // onItemGained: 아이템을 뽑았을 때 (유지 아이템 효과 적용 등), onChange: 메인 화면 갱신
    public static void show(Window owner, StatShop shop, ItemInventory inventory,
                            Consumer<ItemType> onItemGained, Runnable onChange) {
        new ShopDialog(owner, shop, inventory, onItemGained, onChange).dialog.setVisible(true);
    }

    // 화면 전환: 스탯 강화 / 아이템 뽑기
    private void showScreen(boolean vending) {
        showingVending = vending;
        cards.show(cardPanel, vending ? "vending" : "stats");
        titleLabel.setText(vending ? "아이템 뽑기" : "스탯 상점");
        subtitleLabel.setText(vending ? VENDING_SUBTITLE : STATS_SUBTITLE);
        switchButton.setText(vending ? "◀ 스탯 강화" : "아이템 뽑기 ▶");
        messageLabel.setText(" ");
        if (vending) {
            vendingPanel.refresh();
        } else {
            refresh();
        }
    }

    // 강화 자금과 스탯 목록을 다시 그림
    private void refresh() {
        moneyLabel.setText(String.format("강화 자금 : %,d원", shop.getFunds()));
        listPanel.removeAll();
        for (StatShop.Stat stat : StatShop.Stat.values()) {
            listPanel.add(createRow(stat));
        }
        listPanel.revalidate();
        listPanel.repaint();
    }

    private JPanel createRow(StatShop.Stat stat) {
        int level = shop.getLevel(stat);
        boolean maxed = shop.isMaxLevel(stat);
        long price = shop.nextPrice(stat);

        JPanel row = new JPanel(new BorderLayout(15, 0));
        row.setBorder(BorderFactory.createEmptyBorder(10, 0, 10, 0));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 110));

        // 이름 + 강화 단계 (+1, +2 ...). 한 번도 강화 안 했으면 단계 표시 없음
        JLabel name = new JLabel(stat.getDisplayName() + (level > 0 ? "  +" + level : ""));
        name.setFont(new Font("SansSerif", Font.BOLD, 16));
        if (level > 0) {
            name.setForeground(new Color(210, 50, 50));
        }
        JLabel desc = new JLabel(stat.getDescription());
        desc.setFont(new Font("SansSerif", Font.PLAIN, 13));
        desc.setForeground(Color.DARK_GRAY);
        JLabel effect = new JLabel(shop.effectText(stat));
        effect.setFont(new Font("SansSerif", Font.PLAIN, 13));
        JLabel cost = new JLabel(maxed ? "최대 강화 완료" : String.format("다음 강화 가격 : %,d원", price));
        cost.setFont(new Font("SansSerif", Font.BOLD, 13));

        JPanel text = new JPanel();
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        for (JLabel label : new JLabel[] { name, desc, effect, cost }) {
            label.setAlignmentX(Component.LEFT_ALIGNMENT);
            if (text.getComponentCount() > 0) text.add(Box.createVerticalStrut(4));
            text.add(label);
        }

        JButton button = new JButton(maxed ? "MAX" : "강화");
        button.setEnabled(!maxed);
        button.setPreferredSize(new Dimension(90, 36));
        button.addActionListener(e -> {
            StatShop.Result result = shop.buy(stat);
            messageLabel.setText(messageOf(result, stat));
            if (result == StatShop.Result.SUCCESS) {
                onChange.run();
            }
            refresh();
        });

        JPanel buttonWrap = new JPanel(new GridBagLayout());
        buttonWrap.add(button);

        row.add(text, BorderLayout.CENTER);
        row.add(buttonWrap, BorderLayout.EAST);
        return row;
    }

    private String messageOf(StatShop.Result result, StatShop.Stat stat) {
        switch (result) {
            case SUCCESS:          return stat.getDisplayName() + " +" + shop.getLevel(stat) + " 달성!";
            case MAX_LEVEL:        return "이미 최대 단계까지 강화했습니다.";
            case NOT_ENOUGH_FUNDS: return "강화 자금이 부족합니다. 승진하면 강화 자금을 받습니다.";
            default:               return " ";
        }
    }
}
