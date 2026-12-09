package GUIPack;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.imageio.ImageIO;

import Item.ItemEffects;
import Item.ItemInventory;
import Item.ItemType;

// 거래 화면 오른쪽 아래 보유 아이템 칸 (슬레이 더 스파이어 유물 칸처럼 작은 이미지로 나열)
// - 좌클릭하면 이름, 설명, 효과가 작은 창으로 뜸 (바깥을 클릭하거나 같은 칸을 다시 누르면 닫힘)
// - 1회용 아이템은 우클릭으로 사용. 사용한 아이템은 반투명으로 남음
// - 지속 효과가 적용 중이면 테두리와 남은 초가 표시됨
public class ItemBar extends JPanel {

    private static final int COLUMNS = 9;   // 한 줄에 놓는 칸 수 (25개면 3줄)
    private static final int SLOT = 30;     // 칸 크기(px)

    private final Consumer<ItemType> onUse; // 우클릭 사용 (Main.Main 이 처리)
    private final JPanel grid = new JPanel(new GridLayout(0, COLUMNS, 0, 0));
    private final JLabel emptyLabel = new JLabel("보유한 아이템이 없습니다. 상점에서 뽑아보세요.");
    private final JLabel messageLabel = new JLabel(" ");
    private final Map<ItemType, Slot> slots = new EnumMap<>(ItemType.class);
    private final Timer messageTimer;

    private ItemInventory inventory;
    private ItemEffects effects;
    private int shownCount = -1;   // 지금 화면에 그려 둔 아이템 수 (바뀌면 칸을 다시 배치)

    public ItemBar(Consumer<ItemType> onUse) {
        this.onUse = onUse;
        setLayout(new BorderLayout(0, 4));
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color.LIGHT_GRAY),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)));

        JLabel title = new JLabel("보유 아이템");
        title.setFont(new Font("SansSerif", Font.BOLD, 13));
        JLabel hint = new JLabel("좌클릭: 설명  /  우클릭: 사용");
        hint.setFont(new Font("SansSerif", Font.PLAIN, 11));
        hint.setForeground(Color.GRAY);
        JPanel header = new JPanel(new BorderLayout(6, 0));
        header.add(title, BorderLayout.WEST);
        header.add(hint, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        // 좌클릭 설명 창
        infoLabel.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        infoPopup.setLayout(new BorderLayout());
        infoPopup.add(infoLabel, BorderLayout.CENTER);
        infoPopup.addPopupMenuListener(new javax.swing.event.PopupMenuListener() {
            @Override public void popupMenuWillBecomeVisible(javax.swing.event.PopupMenuEvent e) { }
            @Override public void popupMenuWillBecomeInvisible(javax.swing.event.PopupMenuEvent e) {
                infoClosedAt = System.currentTimeMillis();
            }
            @Override public void popupMenuCanceled(javax.swing.event.PopupMenuEvent e) { }
        });

        grid.setOpaque(false);
        emptyLabel.setFont(new Font("SansSerif", Font.PLAIN, 12));
        emptyLabel.setForeground(Color.GRAY);
        JPanel center = new JPanel(new BorderLayout());
        center.add(grid, BorderLayout.NORTH);
        center.add(emptyLabel, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);

        messageLabel.setFont(new Font("SansSerif", Font.BOLD, 12));
        messageLabel.setForeground(new Color(30, 110, 60));
        add(messageLabel, BorderLayout.SOUTH);

        messageTimer = new Timer(4000, e -> messageLabel.setText(" "));
        messageTimer.setRepeats(false);

        // 화면이 바뀌어 아이템 칸이 안 보이게 되면(메인 메뉴, 승진, 게임오버 화면 등) 떠 있던 설명 창을 닫음
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && !isShowing()) {
                // 화면 전환이 끝난 직후에 닫음 (전환 도중에 닫으면 Swing 이 화면을 떼어 내는 중에 목록이 바뀌어 오류가 남)
                SwingUtilities.invokeLater(this::hideInfo);
            }
        });
    }

    // 좌클릭 설명 창
    private final JPopupMenu infoPopup = new JPopupMenu();
    private final JLabel infoLabel = new JLabel();
    private Slot infoSlot;          // 설명 창을 띄운 칸
    private long infoClosedAt = 0;  // 설명 창이 마지막으로 닫힌 시각 (같은 칸을 다시 눌러 닫을 때 바로 다시 열리지 않게)

    // 칸 좌클릭: 설명 창 열기 / 같은 칸이면 닫기
    private void toggleInfo(Slot slot) {
        if (infoPopup.isVisible() && infoSlot == slot) {
            hideInfo();
            return;
        }
        // 방금 이 칸을 눌러서 닫힌 경우 (바깥 클릭으로 닫히는 처리가 먼저 일어남) 다시 열지 않음
        if (infoSlot == slot && System.currentTimeMillis() - infoClosedAt < 250) {
            return;
        }
        infoSlot = slot;
        infoLabel.setText(slot.infoHtml());
        infoPopup.pack();
        Dimension size = infoPopup.getPreferredSize();
        // 칸 위쪽에 띄움 (아이템 칸 영역의 오른쪽 끝을 넘지 않게 왼쪽으로 당김)
        Point slotInBar = SwingUtilities.convertPoint(slot, 0, 0, this);
        int x = Math.min(0, getWidth() - slotInBar.x - size.width);
        infoPopup.show(slot, x, -size.height - 4);
    }

    // 설명 창 닫기
    public void hideInfo() {
        if (infoPopup.isVisible()) {
            infoPopup.setVisible(false);
        }
    }

    // 게임 창 위로 다른 창(일시정지 메뉴, 상점, 비트코인 입력 등)이 뜨면 설명 창을 닫음
    @Override
    public void addNotify() {
        super.addNotify();
        Window window = SwingUtilities.getWindowAncestor(this);
        if (window != null && !windowListening) {
            windowListening = true;
            window.addWindowFocusListener(new java.awt.event.WindowAdapter() {
                @Override
                public void windowLostFocus(java.awt.event.WindowEvent e) {
                    hideInfo();
                }
            });
        }
    }

    private boolean windowListening = false;



    // 보여줄 인벤토리와 효과 연결
    public void bind(ItemInventory inventory, ItemEffects effects) {
        this.inventory = inventory;
        this.effects = effects;
        refresh();
    }

    // 아래쪽에 짧은 안내 문구 (4초 뒤 사라짐)
    public void showMessage(String text) {
        messageLabel.setText(text);
        messageTimer.restart();
    }

    // 보유 목록/사용 여부/남은 시간 다시 그림 (Main.Main 이 자주 부름)
    public void refresh() {
        if (inventory == null) return;
        List<ItemType> owned = inventory.getOwned();
        if (owned.size() != shownCount) {
            grid.removeAll();
            for (ItemType type : owned) {
                grid.add(slots.computeIfAbsent(type, Slot::new));
            }
            // 칸이 한 줄을 다 채우지 않아도 왼쪽부터 같은 크기로 보이게 빈칸 채움
            int filler = (COLUMNS - owned.size() % COLUMNS) % COLUMNS;
            for (int i = 0; i < filler; i++) {
                JPanel empty = new JPanel();
                empty.setOpaque(false);
                empty.setPreferredSize(new Dimension(SLOT, SLOT));
                grid.add(empty);
            }
            emptyLabel.setVisible(owned.isEmpty());
            shownCount = owned.size();
            revalidate();
        }
        for (ItemType type : owned) {
            slots.get(type).updateState();
        }
        // 설명 창이 열려 있으면 남은 시간 등 상태도 바로 갱신
        if (infoPopup.isVisible() && infoSlot != null) {
            String html = infoSlot.infoHtml();
            if (!html.equals(infoLabel.getText())) infoLabel.setText(html);
        }
        repaint();
    }

    // 아이템 이미지 (image/items/<key>.png). 못 읽으면 이름 첫 글자로 만든 그림
    private static final Map<String, Image> IMAGE_CACHE = new java.util.HashMap<>();

    public static Image loadImage(String key) {
        return IMAGE_CACHE.computeIfAbsent(key, k -> {
            try {
                BufferedImage img = ImageIO.read(new File("image/items/" + k + ".png"));
                if (img != null) return img;
            } catch (Exception ignored) {
                // 아래 대체 그림 사용
            }
            BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(200, 205, 215));
            g.fillRoundRect(2, 2, 60, 60, 14, 14);
            g.setColor(Color.DARK_GRAY);
            g.setFont(new Font("SansSerif", Font.BOLD, 30));
            String s = k.isEmpty() ? "?" : k.substring(0, 1).toUpperCase();
            FontMetrics fm = g.getFontMetrics();
            g.drawString(s, 32 - fm.stringWidth(s) / 2, 32 + fm.getAscent() / 2 - 4);
            g.dispose();
            return img;
        });
    }

    // 좌클릭했을 때 뜨는 설명: 이름, 설명, 효과 순서 + 상태
    static String infoHtml(ItemType type, String status) {
        return "<html><body style='width:230px; padding:3px'>"
                + "<b style='font-size:13px'>" + type.getTitle() + "</b><br>"
                + "<i style='color:#555555'>" + type.getDescription() + "</i><br><br>"
                + type.getEffect()
                + (status == null ? "" : "<br><br><span style='color:#1E6E3C'><b>" + status + "</b></span>")
                + "</body></html>";
    }

    // 아이템 한 칸
    private class Slot extends JComponent {
        private final ItemType type;
        private boolean used;
        private long activeMillis;
        private String status = "";

        Slot(ItemType type) {
            this.type = type;
            setPreferredSize(new Dimension(SLOT, SLOT));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    if (SwingUtilities.isRightMouseButton(e)) {
                        hideInfo();
                        onUse.accept(type);
                    } else if (SwingUtilities.isLeftMouseButton(e)) {
                        toggleInfo(Slot.this);
                    }
                }
            });
        }

        void updateState() {
            used = inventory.isUsed(type);
            activeMillis = (effects != null && type.isTimed()) ? effects.remainingMillis(type) : 0;
            if (activeMillis > 0) {
                status = "효과 적용 중 : " + ((activeMillis + 999) / 1000) + "초 남음";
            } else if (type.isPermanent()) {
                status = "효과가 계속 적용 중입니다.";
            } else if (used) {
                status = "사용한 아이템입니다.";
            } else if (type.getKind() == ItemType.Kind.AUTO) {
                status = "게임 오버 직전에 자동으로 사용됩니다.";
            } else {
                status = "우클릭으로 사용";
            }
        }

        String infoHtml() {
            return ItemBar.infoHtml(type, status);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int pad = 1;
            if (used) {
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.3f)); // 사용한 아이템은 반투명
            }
            g.drawImage(loadImage(type.getImageKey()), pad, pad, getWidth() - pad * 2, getHeight() - pad * 2, null);
            g.setComposite(AlphaComposite.SrcOver);
            if (activeMillis > 0) {
                // 효과 적용 중: 노란 테두리 + 남은 초
                g.setColor(new Color(240, 180, 20));
                g.setStroke(new BasicStroke(2f));
                g.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 8, 8);
                String sec = String.valueOf((activeMillis + 999) / 1000);
                g.setFont(new Font("SansSerif", Font.BOLD, 11));
                FontMetrics fm = g.getFontMetrics();
                int w = fm.stringWidth(sec) + 4;
                g.setColor(new Color(0, 0, 0, 170));
                g.fillRoundRect(getWidth() - w - 1, getHeight() - 13, w, 12, 6, 6);
                g.setColor(Color.WHITE);
                g.drawString(sec, getWidth() - w + 1, getHeight() - 3);
            }
            g.dispose();
        }
    }
}
