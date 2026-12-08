package GUIPack;

import javax.swing.*;
import java.awt.*;

import Store.StatShop;

// 스탯 상점 창. 열려 있는 동안 게임은 멈춰 있음(Main 에서 처리). 닫으면 호출한 쪽에서 게임을 이어감.
// 강화는 주식 거래 현금이 아니라 직급별로 받는 "강화 자금"으로 함.
// (아이템은 개편 예정이라 잠시 빼 둠. 아이템 상점 로직은 Store.ItemShop 에 그대로 남아 있음)
public class ShopDialog {

    private final JDialog dialog;
    private final StatShop shop;
    private final Runnable onChange;          // 구매 후 메인 화면 갱신

    private final JLabel moneyLabel = new JLabel();
    private final JLabel messageLabel = new JLabel(" ");
    private final JPanel listPanel = new JPanel();

    private ShopDialog(Window owner, StatShop shop, Runnable onChange) {
        this.shop = shop;
        this.onChange = onChange;

        dialog = new JDialog(owner, "상점", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(BorderFactory.createEmptyBorder(20, 25, 20, 25));

        JLabel title = new JLabel("스탯 상점");
        title.setFont(new Font("SansSerif", Font.BOLD, 24));
        JLabel subtitle = new JLabel("스탯마다 최대 " + StatShop.MAX_LEVEL + "번까지 강화할 수 있습니다. 강화 자금은 주식 거래 돈과 별개입니다.");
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
        root.add(listPanel, BorderLayout.CENTER);

        messageLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
        JButton close = new JButton("닫기");
        close.addActionListener(e -> dialog.dispose());
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(messageLabel, BorderLayout.CENTER);
        bottom.add(close, BorderLayout.EAST);
        root.add(bottom, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.getRootPane().registerKeyboardAction(
                e -> dialog.dispose(),
                KeyStroke.getKeyStroke("ESCAPE"),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        refresh();
        dialog.setSize(620, 640);
        dialog.setLocationRelativeTo(owner);
    }

    // 상점 창을 열고, 닫힐 때까지 기다림(모달)
    public static void show(Window owner, StatShop shop, Runnable onChange) {
        new ShopDialog(owner, shop, onChange).dialog.setVisible(true);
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
