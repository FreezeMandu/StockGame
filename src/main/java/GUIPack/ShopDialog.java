package GUIPack;

import javax.swing.*;
import java.awt.*;
import java.util.function.DoubleSupplier;

import Store.ItemShop;

// 아이템 상점 창. 열려 있는 동안 게임은 멈춰 있음(Main 에서 처리). 닫으면 호출한 쪽에서 게임을 이어감.
public class ShopDialog {

    private final JDialog dialog;
    private final ItemShop shop;
    private final DoubleSupplier startMoney;  // 가격 계산 기준(현재 시작 자금)
    private final ItemShop.Wallet wallet;
    private final Runnable onChange;          // 구매 후 메인 화면 갱신

    private final JLabel moneyLabel = new JLabel();
    private final JLabel messageLabel = new JLabel(" ");
    private final JPanel listPanel = new JPanel();

    private ShopDialog(Window owner, ItemShop shop, DoubleSupplier startMoney,
                       ItemShop.Wallet wallet, Runnable onChange) {
        this.shop = shop;
        this.startMoney = startMoney;
        this.wallet = wallet;
        this.onChange = onChange;

        dialog = new JDialog(owner, "상점", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(BorderFactory.createEmptyBorder(20, 25, 20, 25));

        JLabel title = new JLabel("아이템 상점");
        title.setFont(new Font("SansSerif", Font.BOLD, 24));
        moneyLabel.setFont(new Font("SansSerif", Font.BOLD, 15));

        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        moneyLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        top.add(title);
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
        dialog.setSize(520, 380);
        dialog.setLocationRelativeTo(owner);
    }

    // 상점 창을 열고, 닫힐 때까지 기다림(모달)
    public static void show(Window owner, ItemShop shop, DoubleSupplier startMoney,
                            ItemShop.Wallet wallet, Runnable onChange) {
        new ShopDialog(owner, shop, startMoney, wallet, onChange).dialog.setVisible(true);
    }

    // 보유 현금과 상품 목록을 다시 그림
    private void refresh() {
        moneyLabel.setText(String.format("보유 현금 : %,.0f원", wallet.balance()));
        listPanel.removeAll();
        for (ItemShop.Entry entry : shop.getEntries()) {
            listPanel.add(createRow(entry));
        }
        listPanel.revalidate();
        listPanel.repaint();
    }

    private JPanel createRow(ItemShop.Entry entry) {
        long price = shop.priceOf(entry, startMoney.getAsDouble());
        boolean owned = shop.isOwned(entry);

        JPanel row = new JPanel(new BorderLayout(15, 0));
        row.setBorder(BorderFactory.createEmptyBorder(12, 0, 12, 0));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 100));

        JLabel name = new JLabel(shop.getItem(entry).getName());
        name.setFont(new Font("SansSerif", Font.BOLD, 16));
        JLabel desc = new JLabel(entry.getDescription());
        desc.setFont(new Font("SansSerif", Font.PLAIN, 13));
        desc.setForeground(Color.DARK_GRAY);
        JLabel cost = new JLabel(String.format("%,d원", price));
        cost.setFont(new Font("SansSerif", Font.BOLD, 13));

        JPanel text = new JPanel();
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        name.setAlignmentX(Component.LEFT_ALIGNMENT);
        desc.setAlignmentX(Component.LEFT_ALIGNMENT);
        cost.setAlignmentX(Component.LEFT_ALIGNMENT);
        text.add(name);
        text.add(Box.createVerticalStrut(4));
        text.add(desc);
        text.add(Box.createVerticalStrut(4));
        text.add(cost);

        JButton button = new JButton(owned ? "보유 중" : "구매");
        button.setEnabled(!owned);
        button.setPreferredSize(new Dimension(90, 36));
        button.addActionListener(e -> {
            ItemShop.Result result = shop.buy(entry, startMoney.getAsDouble(), wallet);
            messageLabel.setText(messageOf(result, shop.getItem(entry).getName()));
            if (result == ItemShop.Result.SUCCESS) {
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

    private static String messageOf(ItemShop.Result result, String itemName) {
        switch (result) {
            case SUCCESS:          return itemName + "을(를) 구매했습니다.";
            case ALREADY_OWNED:    return "이미 가지고 있는 아이템입니다.";
            case NOT_ENOUGH_MONEY: return "보유 현금이 부족합니다.";
            case WOULD_GAME_OVER:  return "구매하면 총 재산이 게임오버 기준 이하가 되어 살 수 없습니다.";
            default:               return " ";
        }
    }
}
