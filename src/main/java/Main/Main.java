package Main;//package stockgame;

import java.awt.event.ActionEvent;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;

import javax.swing.AbstractAction;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import Event.Ending;
import Event.Gameover;
import Event.Opening;
import Event.Promotion;
import Event.Rate;
import GUIPack.GUI;
import GUIPack.ItemBar;
import GUIPack.RankDialog;
import GUIPack.ShopDialog;
import GUIPack.StartScreen;
import Item.ItemEffects;
import Item.ItemInventory;
import Item.ItemManager;
import Item.ItemType;
import News.News;
import News.NewsArticle;
import News.NewsConfig;
import News.PriceChange;
import Store.StatShop;

public class Main extends JFrame {
    private static final int UPDATE_INTERVAL = 2000;
    private static final int MAX_HISTORY = 60;
    // 뉴스/실적 효과가 지속되는 주가 갱신 횟수 (10회 = 보통 속도에서 20초)
    private static final int NEWS_EFFECT_TICKS = 10;

    // 주식 데이터
    final List<Stock> stocks = new ArrayList<>();
    private final Random random = new Random();
    private Stock selectedStock;

    // 주식 시장 타이머
    private Timer marketTimer;
    // 실적 발표 / 금리 변동까지 남은 시간 표시용 타이머 (화면 표시만 함)
    private Timer countdownTimer;

    // 게임 시작 여부
    private boolean gameStarted = false;
    // 시작 화면
    private StartScreen startScreen;
    // 오프닝 화면
    private Opening openingScreen;
    // 엔딩 화면
    private Ending endingScreen;
    // 게임오버 화면
    private Gameover overScreen;
    // 뉴스 시스템 중복 실행 방지
    private boolean newsStarted = false;
    private News news; // 뉴스 시스템
    // 뉴스 시스템이 쓰는 옛 아이템 연결 (지금은 등록된 아이템 없음. 새 아이템은 아래 inventory 사용)
    private ItemManager items;
    // 스탯 상점
    private StatShop stats;
    // 보유 아이템 (뽑기로 얻음. 승진해도 유지, 게임오버하면 초기화)
    private final ItemInventory inventory = new ItemInventory();
    // 10초/5초 지속 아이템 효과 (게임이 멈추면 남은 시간도 멈춤)
    private final ItemEffects effects = new ItemEffects();
    // 뉴스/금리/실적 발표를 멈춰 두고 있는 아이템 (스톱워치, 소주, 빨간약, 파란약)
    private final EnumSet<ItemType> holdingEffects = EnumSet.noneOf(ItemType.class);
    // 게임 속도 (2배속 아이템 2.0, 0.5배속 아이템 0.5)
    private double speed = 1.0;

    //초기 자금
    private double startMoney = loadStartMoney();
    // 플레이 세션 내 자금
    private double money = startMoney;
    // 승진 목표 금액
    private double targetMoney = startMoney * 2;
    // 게임오버 조건 금액
    private double overMoney = startMoney * 0.25;
    // 목표 금액 복사본
    private double copyStart = startMoney;
    private double copyTarget = targetMoney;
    private double copyOver = overMoney;
    // 직급
    private int rank = 0;
    private String[] rankNames = { "사원", "대리", "과장", "차장", "부장" };
    // 승진 시스템 객체
    private Promotion promotion;
    // 금리 객체 생성
    private Rate rate = new Rate();

    // 팝업 자리: 뉴스 / 실적 발표 / 금리 발표 창은 한 번에 하나만 뜸.
    // 창을 띄우려면 tryOpenPopup() 으로 자리를 받아야 하고, 닫히면 closePopup() 으로 돌려줌.
    // (뉴스는 별도 스레드에서 부르므로 lock 으로 보호)
    private final Object popupLock = new Object();
    private boolean popupOpen = false;
    
    // 오프닝 여부
    private boolean open = false;
    // GUI 화면 객체
    private GUI gui;

    public void applyNewsChange(PriceChange change) { // 뉴스 변동률
        // 실적 발표인지 일반 뉴스인지에 따라 스탯 강화 배수 적용 (+, - 모두 커짐)
        double multiplier = change.isEarnings()
                ? stats.getEarningsMultiplier()
                : stats.getNewsMultiplier();
        for (Stock stock : stocks) {
            if (change.getStockCodes().contains(stock.stockCode)) {
                stock.newsChange = change.getChangePercent(stock.stockCode) * multiplier;
                stock.newsTicksLeft = NEWS_EFFECT_TICKS; // 주가 갱신 10회 동안 지속 (보통 속도에서 20초. 일시정지/스톱워치 중에는 안 줄어듦)
            }
        }
    }
    
    // 팝업 자리 받기. 다른 창이 떠 있으면 false
    private boolean tryOpenPopup() {
        synchronized (popupLock) {
            if (popupOpen) {
                return false;
            }
            popupOpen = true;
            return true;
        }
    }

    // 팝업 자리 돌려주기
    private void closePopup() {
        synchronized (popupLock) {
            popupOpen = false;
        }
    }

    // DB 파일 경로: 프로젝트 루트(작업 디렉터리) 기준 상대경로. news/와 같은 방식
    static String dbUrl(String fileName) {
        return "jdbc:sqlite:src/main/java/DB/" + fileName;
    }

    // DB 로딩
    private static double loadStartMoney() {
        try (Connection conn = DriverManager.getConnection(dbUrl("game.db"));
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT start_money FROM player WHERE id = 1")) {
            if (rs.next()) {
                return rs.getDouble("start_money");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 10000000; // DB를 읽지 못하면 기본값 사용
    }

    // 진행 상황 불러오기 (게임 최초 실행 시 1회). have_money 가 0 이하면 저장 기록이 없는 것으로 보고 새 게임으로 시작
    private void loadGame() {
        try (Connection conn = DriverManager.getConnection(dbUrl("game.db"));
             Statement stmt = conn.createStatement()) {
            try (ResultSet rs = stmt.executeQuery("SELECT level, cash, have_money FROM player WHERE id = 1")) {
                if (!rs.next() || rs.getLong("have_money") <= 0) {
                    return;
                }
                // DB level 은 1(사원) ~ 5(부장), rank 는 0 ~ 4
                rank = Math.max(0, Math.min(rs.getInt("level") - 1, rankNames.length - 1));
                // 승진할 때마다 2배가 되는 금액들을 직급에 맞게 복원 (checkPromotion 과 같은 규칙)
                long scale = 1L << rank;
                copyStart = startMoney * scale;
                copyTarget = targetMoney * scale;
                copyOver = overMoney * scale;
                stats.setFunds(rs.getLong("cash"));
                money = rs.getLong("have_money");
            }
            try (ResultSet rs = stmt.executeQuery("SELECT name, count FROM stocks")) {
                while (rs.next()) {
                    for (Stock stock : stocks) {
                        if (stock.name.equals(rs.getString("name"))) {
                            stock.ownedShares = Math.max(0, rs.getInt("count"));
                            // shortcut: 평균 매수가는 저장하지 않아 현재가로 둠, 수익률 표시가 필요하면 칼럼 추가
                            stock.averageBuyPrice = stock.ownedShares > 0 ? stock.price : 0;
                        }
                    }
                }
            }
            // 스탯 강화 단계. name 은 StatShop.Stat 이름(BASE, NEWS, RATE, EARNINGS)
            try (ResultSet rs = stmt.executeQuery("SELECT name, level FROM stats")) {
                while (rs.next()) {
                    try {
                        stats.setLevel(StatShop.Stat.valueOf(rs.getString("name")), rs.getInt("level"));
                    } catch (IllegalArgumentException e) {
                        System.err.println("[스탯 테이블] Stat 에 없는 이름 무시: " + rs.getString("name"));
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("[진행 상황 불러오기 오류] : " + e.getMessage());
        }
    }

    // 진행 상황 저장 ("메인 메뉴로 나가기&저장"). 실패하면 이전 저장 상태 그대로 유지
    private void saveGame() {
        try (Connection conn = DriverManager.getConnection(dbUrl("game.db"));
             Statement stmt = conn.createStatement()) {
            conn.setAutoCommit(false); // player, stocks, stats 를 한 번에 저장 (중간 실패 시 모두 취소)
            try {
                stmt.executeUpdate("UPDATE player SET"
                        + " level = " + (rank + 1)
                        + ", cash = " + stats.getFunds()
                        + ", have_money = " + Math.round(money)
                        + ", total_money = " + Math.round(calculateTotalAsset())
                        + " WHERE id = 1");
                stmt.executeUpdate("DELETE FROM stocks");
                for (Stock stock : stocks) {
                    if (stock.ownedShares > 0) {
                        stmt.executeUpdate("INSERT INTO stocks (name, count) VALUES ('"
                                + stock.name + "', " + stock.ownedShares + ")");
                    }
                }
                // 스탯 강화 단계. DB 에 행이 없는 새 스탯이면 행을 만들어 저장
                for (StatShop.Stat stat : StatShop.Stat.values()) {
                    stmt.executeUpdate("INSERT INTO stats (name, level) VALUES ('" + stat.name() + "', "
                            + stats.getLevel(stat) + ") ON CONFLICT(name) DO UPDATE SET level = excluded.level");
                }
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            System.err.println("[진행 상황 저장 오류] : " + e.getMessage());
        }
    }

    // 생성자
    public Main() {

        // 주식 종목 생성
        createStocks();

        // 뉴스 시스템용 옛 아이템 연결 (빈 목록. 새 아이템 효과는 Main.Main 의 useItem 에서 처리)
        items = new ItemManager();
        // 스탯 상점. 사원 강화 자금으로 시작
        stats = new StatShop();
        stats.setFundsForRank(rank);
        // 저장된 진행 상황(직급, 강화 자금, 현금, 보유 주식) 불러오기
        loadGame();

        // 첫 번째 종목 선택
        selectedStock = stocks.get(0);

        // 금리 발표 창도 팝업 자리를 받아야 뜸 (뉴스/실적 창이 떠 있으면 다음 확인 때 다시 시도)
        rate.setPopupGate(this::tryOpenPopup, this::closePopup);

        setTitle("가상 주식 게임");
        setSize(1100, 700);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        // GUI에 전달할 종목 이름 목록
        List<String> stockNames = new ArrayList<>();

        for (Stock stock : stocks) {
            stockNames.add(stock.name);
        }

        // 거래 화면 생성
    gui = new GUI(
            stockNames,
            this::changeSelectedStock,
            this::buyStock,
            this::sellStock,
            this::openShop,
            this::useItem,
            this::openRank
    );
    gui.getItemBar().bind(inventory, effects);

    // 시작 화면 생성
    startScreen = new StartScreen(this::startGame);

    // 처음에는 시작 화면 표시
    setContentPane(startScreen);

    // ESC 키 입력 설정
    getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(
            KeyStroke.getKeyStroke("ESCAPE"),
            "pauseMenu"
    );

    // 관리자 모드(테스트용): F1 을 누르면 강화 자금이 9999999999999999원 (상점 창 안에서도 F1 사용 가능)
    getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(
            KeyStroke.getKeyStroke("F1"),
            "adminFunds"
    );
    getRootPane().getActionMap().put("adminFunds",
            new AbstractAction() {
                public void actionPerformed(ActionEvent e) {
                    stats.setAdminFunds();
                    gui.getItemBar().showMessage(String.format("관리자 모드: 강화 자금 %,d원", stats.getFunds()));
                }
            }
    );

    getRootPane().getActionMap().put("pauseMenu",
            new AbstractAction() {
                public void actionPerformed(ActionEvent e) {
                    openPauseMenu();
                }
            }
    );

    setVisible(true);

        // 처음 화면 정보 표시
        refreshScreen();   

        // 남은 시간 표시: 0.25초마다 화면만 갱신 (일시정지 중에는 각 시스템이 남은 시간을 멈춰 두므로 숫자도 멈춤)
        countdownTimer = new Timer(250, e -> refreshCountdown());
        countdownTimer.start();
        
    }
    
    // 승진 조건 확인
    private void checkPromotion() {
        // 목표금액 달성 시
        if (money >= copyTarget) {
            // 더 이상 직급이 없다면 엔딩
            if (rank >= rankNames.length - 1) {
                showEnding();
                // 엔딩이면 승진 처리를 하지 않고 바로 끝냄 (rank++ 로 rankNames 범위를 벗어나는 크래시 방지)
                return;
            }
            // 직급 상승
            rank++;
            // 승진한 직급 이름을 미리 저장
            String newRank = rankNames[rank];
            // 강화 단계는 유지하고, 강화 자금만 새 직급 금액으로 다시 채움
            stats.setFundsForRank(rank);
            // 시작 금액을 2배로 증가
            copyStart *= 2;
            // 다음 목표 금액을 2배로 증가
            copyTarget *= 2;
            // 게임 오버 금액을 2배로 증가
            copyOver *= 2;
            // 보유 주식과 최근 주식기록 삭제
            clearHoldings();
            // 현금을 새로운 시작 금액으로 초기화
            money = copyStart;
            // 화면 갱신
            refreshScreen();
            // 일시정지
            gameStarted = false;
            if (marketTimer != null) {
                marketTimer.stop();
            }
            if (news != null) news.pause();
            rate.pause();
            effects.pause();
            // 승진 창 표시
            promotion = new Promotion(this::resumeGame, newRank);
            setContentPane(promotion);
        }
    }

    // 엔딩: 모든 타이머와 뉴스를 완전히 멈추고 엔딩 화면 표시
    private void showEnding() {
        gameStarted = false;
        // 주식 시장 정지
        if (marketTimer != null) {
            marketTimer.stop();
        }
        // 남은 시간 표시 정지
        if (countdownTimer != null) {
            countdownTimer.stop();
        }
        // 뉴스, 실적 발표 완전 정지 (엔딩 화면 위에 뉴스창이 뜨지 않도록)
        if (news != null) news.stop();
        // 금리 발표 정지
        rate.pause();
        effects.pause();
        // 엔딩 화면 표시
        endingScreen = new Ending();
        setContentPane(endingScreen);
        revalidate();
        repaint();
    }
    
    // 게임오버 조건 확인
    private void checkGameover() {
        // 총 재산이 게임오버 기준 이하일 때
        if (calculateTotalAsset() <= copyOver) {
            // 집문서: 게임 오버를 한 번 막고 시작 금액만큼 돈을 줌
            if (inventory.isUsable(ItemType.DOCUMENT)) {
                inventory.markUsed(ItemType.DOCUMENT);
                money += copyStart;
                gui.getItemBar().showMessage(String.format("집문서 발동! 게임 오버 방지 +%,.0f원", copyStart));
                gui.getItemBar().refresh();
                refreshScreen();
                return;
            }
        	// 일시정지
            gameStarted = false;
            if (marketTimer != null) {
                marketTimer.stop();
            }
            if (news != null) news.pause();
            rate.pause();
            effects.pause();
            // 직급 초기화
            rank = 0;
            open = false;
            // 시작 자금 초기화
            copyStart = startMoney;
            // 목표 금액 초기화
            copyTarget = targetMoney;
            // 게임오버 금액 초기화
            copyOver = overMoney;
            // 보유 주식과 최근 주식기록 삭제
            clearHoldings();
            // 강화한 스탯과 강화 자금 초기화 (사원 금액으로)
            stats.resetAll();
            // 아이템과 아이템 효과 초기화
            resetItems();
            // 현금을 시작 금액으로 초기화
            money = startMoney;
            // 화면 갱신
            refreshScreen();
            // 게임오버 표시
            overScreen = new Gameover(this::showMenu);
            setContentPane(overScreen);
        }
    }
    
    // 전체 주식의 변동률을 숫자 목록으로 반환
    private List<Double> getStockChangeRates() {

        List<Double> rates = new ArrayList<>();

        for (Stock stock : stocks) {
            rates.add(stock.changeRate);
        }

        return rates;
    }
    
    private void startGame() {
    	// 처음 딱 한 번만 오프닝 화면으로 전환
        if (open == false) {
            open = true;
            openingScreen = new Opening(this::startGame);
            setContentPane(openingScreen);
            revalidate();
            repaint();
            return;
        }
        if (gameStarted) {
            return;
        }

        gameStarted = true;

        // 거래 화면 표시
        setContentPane(gui);
        revalidate();
        repaint();

        // 화면 정보 갱신
        refreshScreen();

        // 주식 시장 타이머 생성
        if (marketTimer == null) {
            marketTimer = new Timer(UPDATE_INTERVAL, e -> {
                // 스톱워치 효과 중에는 주가가 움직이지 않음 (매수/매도는 가능)
                if (effects.isActive(ItemType.STOPWATCH)) return;
                // 주가 갱신
                updateMarket(e);
                // 승진 조건 확인
                checkPromotion();
                // 승진/엔딩으로 게임이 멈췄다면 이번 갱신은 여기서 끝 (멈춘 화면 위에 금리 발표창이 뜨지 않도록)
                if (!gameStarted) return;
                // 게임오버 확인
                checkGameover();
                if (!gameStarted) return;
                // 금리 확인
                rate.checkRate(getStockChangeRates(), this);
            });
            marketTimer.setInitialDelay(2000);
        }
        // 게임 속도 반영 (2배속이면 1초마다, 0.5배속이면 4초마다 주가 갱신)
        marketTimer.setDelay(marketDelay());
        marketTimer.start();
        // 금리 발표 시간 흐르기 시작
        rate.resume();
        effects.resume();

        // 뉴스 시스템: 처음엔 시작, 메인 메뉴에서 다시 들어오면 이어서 진행
        if (!newsStarted) {
            newsStarted = true;
            // 뉴스 시스템 시작. 실패하면 조용히 넘어가지 않고 원인을 창으로 보여줌
            // (예전에 뉴스 시스템이 조용히 실패해서 실적 발표가 --:-- 로만 보이고 원인을 찾기 어려웠음)
            try {
                news = new News(new NewsConfig(), items);
                // 뉴스/실적 창이 뜨면 금리 카운트다운도 멈추고, 닫히면 다시 흐름 (Rate 는 Swing 스레드에서만 다룸)
                news.setPopupGate(
                        () -> {
                            if (!tryOpenPopup()) {
                                return false;
                            }
                            SwingUtilities.invokeLater(rate::hold);
                            return true;
                        },
                        () -> {
                            closePopup();
                            SwingUtilities.invokeLater(rate::release);
                        }
                );
                news.start(change -> SwingUtilities.invokeLater(() -> applyNewsChange(change)));
                news.setEarningsSpeed(speed);
            } catch (Throwable error) {
                error.printStackTrace(); // 자세한 내용은 콘솔에
                news = null;
                // 원인은 첫 줄만 보여줌 (자세한 내용은 콘솔)
                String reason = String.valueOf(error).split("\n")[0];
                JOptionPane.showMessageDialog(this,
                        "뉴스/실적 발표 시스템을 시작하지 못했습니다.\n"
                                + "프로젝트를 다시 빌드(Clean)한 뒤 실행해 보세요.\n\n원인: " + reason,
                        "뉴스 시스템 오류", JOptionPane.ERROR_MESSAGE);
            }
        } else {
            news.resume();
        }
        // 금리 발표 창이 떠 있는 동안 뉴스/실적 타이머 정지 (게임 일시정지와는 따로 셈)
        rate.setNewsControl(
            () -> {
                if (news != null) {
                    news.hold();
                }
            },
            () -> {
                if (news != null) {
                    news.release();
                }
            }
        );
    }

    // 일시정지 메뉴 열기
    private void openPauseMenu() {

        // 게임 중이 아닐 때는 실행하지 않음
        if (!gameStarted) {
            return;
        }

        // 게임 정지
        gameStarted = false;

        if (marketTimer != null) {
            marketTimer.stop();
        }
        
        // 뉴스 정지
        if (news != null) news.pause();
        // 금리 발표 시간 정지
        rate.pause();
        effects.pause();

        // GUI에 일시정지 메뉴 표시 요청
        gui.showPauseMenu(
                this,
                this::resumeGame,
                () -> { saveGame(); showMenu(); } // 메인 메뉴로 나가기&저장
        );
    }

    // 상점 열기: 열려 있는 동안 시장과 뉴스를 멈추고, 닫으면 이어서 진행
    private void openShop() {
        // 게임 중이 아닐 때는 실행하지 않음
        if (!gameStarted) {
            return;
        }

        gameStarted = false;
        if (marketTimer != null) {
            marketTimer.stop();
        }
        if (news != null) news.pause();
        rate.pause();
        effects.pause();

        // 강화는 직급별 강화 자금으로 함 (주식 거래 현금 money 와 별개)
        // 스탯 강화와 아이템 뽑기 모두 강화 자금으로 함
        ShopDialog.show(
                this,
                stats,
                inventory,
                this::onItemGained,
                this::refreshScreen
        );

        resumeGame();
    }

    // 직급 창 열기 (거래 화면 왼쪽 위 직급 버튼): 열려 있는 동안 시장/뉴스/금리/아이템 효과를 멈추고, 닫으면 이어서 진행
    private void openRank() {
        // 게임 중이 아닐 때는 실행하지 않음
        if (!gameStarted) {
            return;
        }
        // 직급별 강화 자금 (StatShop 과 같은 금액)
        long[] rankFunds = new long[rankNames.length];
        for (int i = 0; i < rankNames.length; i++) {
            rankFunds[i] = StatShop.fundsForRank(i);
        }
        runPaused(() -> RankDialog.show(this, rankNames, rank, money, copyTarget, copyOver, rankFunds));
    }

    // 게임 재개
    private void resumeGame() {

        gameStarted = true;

        // 거래 화면으로 복귀
        setContentPane(gui);
        revalidate();
        repaint();

        // 주식 시장 재개
        if (marketTimer != null) {
            marketTimer.start();
        }
        
        // 뉴스 재개
        if (news != null) news.resume();
        // 금리 발표 시간 재개
        rate.resume();
        effects.resume();
    }

    // 메인 메뉴로 이동
    private void showMenu() {

        gameStarted = false;

        // 주식 시장 정지
        if (marketTimer != null) {
            marketTimer.stop();
        }
        
        if (news != null) news.pause();
        rate.pause();
        effects.pause();

        // 시작 화면 표시
        setContentPane(startScreen);
        revalidate();
        repaint();
    }

    // 주식 종목 생성
    //id: 1, 전자 기업
    //id: 2, 증권사(보험 포함)
    private void createStocks() {
        stocks.add(new Stock("SS","칠성 전자", 80000, 1));
        stocks.add(new Stock("KT","KC 통신사", 72000, 0));
        stocks.add(new Stock("LG","RG 전자제품", 38000, 1));
        stocks.add(new Stock("NX","낙슨", 61000, 0));
        stocks.add(new Stock("HD","형대 자동차", 44000, 0));
        stocks.add(new Stock("BS","봉산은행", 53000, 2));
        stocks.add(new Stock("HH","일화생명", 41000, 2));
        stocks.add(new Stock("CP","쿠방", 65000, 0));
        stocks.add(new Stock("KK","가가오톡", 25000, 0));
        stocks.add(new Stock("NS","눙심", 35000, 0));
    }

    // 종목 선택 이벤트
    private void changeSelectedStock(ActionEvent event) {
        int index = gui.getSelectedStockIndex();
        if (index >= 0 && index < stocks.size()) {
            selectedStock = stocks.get(index);
            // 화면 갱신
            refreshScreen();
        }
    }

    // 주가 갱신 이벤트
    private void updateMarket(ActionEvent event) {
        updateStocks();
        // 주가 변경으로 화면 갱신
        refreshScreen();
    }

    // 전체 주가 변동
    private void updateStocks() {
        for (Stock stock : stocks) {
        	// 기본 -2% ~ +2% 랜덤 변동률. 기본 변동률 강화 스탯만큼 최대값(+)만 올라감
        	double minChange = -StatShop.BASE_CHANGE_PERCENT;
        	double maxChange = StatShop.BASE_CHANGE_PERCENT + stats.getBaseMaxBonus();
        	// 화분, 키캡키링: 최소 기본 변동률 -1%
        	if (effects.isActive(ItemType.POT) || effects.isActive(ItemType.KEYCAP_KEYRING)) {
        	    minChange = -1.0;
        	}
        	// 키캡키링: 최대 기본 변동률도 1%
        	if (effects.isActive(ItemType.KEYCAP_KEYRING)) {
        	    maxChange = 1.0;
        	}
        	double changeRate = minChange + random.nextDouble() * (maxChange - minChange);
        	// 네잎클로버: 기본 변동률 2배
        	if (effects.isActive(ItemType.FOUR_LEAF_CLOVER)) {
        	    changeRate *= 2;
        	}
        	// 뉴스 효과가 아직 지속 중인지 확인 (갱신 횟수로 셈)
        	double newsChange = 0;
        	if (stock.newsTicksLeft > 0) {
        	    newsChange = stock.newsChange;
        	    stock.newsTicksLeft--;
        	}
        	newsChange = (random.nextDouble() * newsChange);
        	// 금리 변동률 강화 스탯만큼 금리 효과가 커짐 (+, - 모두)
        	double rateChange = rate.getRateChange() * stats.getRateMultiplier();
        	double totalChange = changeRate + newsChange + rateChange;
        	// 소주: 모든 변동률 3배
        	if (effects.isActive(ItemType.SOJU)) {
        	    totalChange *= 3;
        	}
        	// 인형: 모든 변동률 반대
        	if (effects.isActive(ItemType.TEDDY_BEAR)) {
        	    totalChange = -totalChange;
        	}
        	// 빨간약: 떨어지지 않음 / 파란약: 오르지 않음
        	if (effects.isActive(ItemType.RED_PILL)) {
        	    totalChange = Math.max(0, totalChange);
        	}
        	if (effects.isActive(ItemType.BLUE_PILL)) {
        	    totalChange = Math.min(0, totalChange);
        	}
        	// 주가 변동 + 기록
        	setStockPrice(stock, stock.price * (1 + totalChange / 100.0));
        }
    }

    // 주가를 바꾸고 기록함 (100원 아래로는 안 내려감)
    private void setStockPrice(Stock stock, double newPrice) {
        stock.price = Math.max(100, Math.round(newPrice));
        // 현재 가격 기록
        stock.priceHistory.add(stock.price);
        // 최근 60개 가격만 유지
        if (stock.priceHistory.size() > MAX_HISTORY) {
            stock.priceHistory.remove(0);
        }
        updateChangeRate(stock);
    }

    // 현재 가격과 최근 가격 평균의 차이를 백분율로 계산
    private void updateChangeRate(Stock stock) {
        double average = historyAverage(stock);
        stock.changeRate = ((stock.price - average) / average) * 100.0;
    }

    // 최근 가격(최대 60개) 평균
    private double historyAverage(Stock stock) {
        double sum = 0;
        for (double price : stock.priceHistory) {
            sum += price;
        }
        return sum / stock.priceHistory.size();
    }

    // 실적 발표 / 금리 변동까지 남은 시간 표시 갱신
    private void refreshCountdown() {
        // 지속 아이템 효과 확인 (끝났으면 멈춰 둔 뉴스/금리/실적 다시 흐르게)
        updateItemEffects();
        // 금리 발표 확인도 여기서 자주(0.25초마다) 함: 다른 팝업이 닫히자마자 바로 차례를 받을 수 있도록
        // (일시정지 중이거나 다른 팝업이 떠 있으면 Rate 안에서 알아서 넘어감)
        if (gameStarted) {
            rate.checkRate(getStockChangeRates(), this);
        }
        long earningsMillis = (news != null) ? news.getEarningsRemainingMillis() : -1;
        // 게임을 한 번도 시작하지 않았으면 금리 시간도 --:-- 로 표시
        long rateMillis = newsStarted ? rate.getRemainingMillis() : -1;
        gui.updateCountdown(earningsMillis, rateMillis, rate.isAnnouncing());
    }

    // 화면 전체 갱신
    private void refreshScreen() {

        // 선택 종목 정보 전달
        gui.updateInformation(
                selectedStock.name,
                rankNames[rank],
                selectedStock.price,
                selectedStock.changeRate,
                selectedStock.ownedShares,
                selectedStock.averageBuyPrice,
                money,
                calculateTotalAsset()
        );
        // 승진 목표 금액
        gui.updatePromotionTarget(copyTarget);

        // 전체 종목 목록에 전달할 데이터 생성
        List<GUI.StockView> stockViews = new ArrayList<>();
        for (Stock stock : stocks) {
            stockViews.add(
                    new GUI.StockView(
                            stock.name,
                            stock.price,
                            stock.changeRate
                    )
            );
        }

        // GUI의 전체 종목 목록 갱신
        gui.updateStockList(stockViews);

        // 선택 종목의 그래프 갱신
        gui.updateGraph(
                selectedStock.name,
                selectedStock.price,
                selectedStock.priceHistory
        );
    }

    // 주식 매수
    private void buyStock(int quantity) {
        // 독수리 타법: 1주씩만
        if (inventory.has(ItemType.EAGLE_TYPING)) {
            quantity = 1;
        }
        // 1주 구매 비용 (독수리 타법, 0.5배속이면 2배씩)
        double unitCost = selectedStock.price * tradeMultiplier();
        // 구매에 필요한 금액
        double totalPrice = unitCost * quantity;
        // 보유 현금 확인
        if (money < totalPrice) {
            int i = (int) (money / unitCost);
            if (i < 1) {
                return;
            }
            quantity = i;
            totalPrice = i * unitCost;
        }
        // 기존 보유 주식의 총 매수 금액 (평균 매수가는 시장 가격 기준으로 기록)
        double oldTotal =
                selectedStock.averageBuyPrice
                        * selectedStock.ownedShares;
        // 기존 주식과 새로 구매하는 주식의 금액 합산
        double newTotal = oldTotal + selectedStock.price * quantity;
        // 보유 현금 차감
        money -= totalPrice;
        // 보유 주식 수량 증가
        selectedStock.ownedShares += quantity;
        // 새로운 1주당 평균 매수가 계산
        selectedStock.averageBuyPrice =
                newTotal / selectedStock.ownedShares;
        // 화면 갱신
        refreshScreen();
    }

    // 주식 매도
    private void sellStock(int quantity) {
        // 독수리 타법: 1주씩만
        if (inventory.has(ItemType.EAGLE_TYPING)) {
            quantity = 1;
        }
        // 보유 수량 확인
        if (selectedStock.ownedShares < quantity) {
            if (selectedStock.ownedShares == 0) {
                return;
            }
            // 보유한만큼 매도
            quantity = selectedStock.ownedShares;
        }
        // 판매 금액 계산 (독수리 타법, 0.5배속이면 2배씩)
        double totalPrice =
                selectedStock.price * quantity * tradeMultiplier();
        // 현금 증가
        money += totalPrice;
        // 보유 주식 수량 감소
        selectedStock.ownedShares -= quantity;
        // 모든 주식을 판매했다면 평균 매수가 초기화
        if (selectedStock.ownedShares == 0) {
            selectedStock.averageBuyPrice = 0;
        }
        // 승진 조건 확인
        checkPromotion();
        // 게임오버 확인
        checkGameover();
        // 화면 갱신
        refreshScreen();
    }

    // 총 재산 계산
    private double calculateTotalAsset() {
        double total = money;
        // 모든 종목의 보유 주식 가치 계산 (팔 때 받는 금액 기준)
        for (Stock stock : stocks) {
            total += stock.price * stock.ownedShares * tradeMultiplier();
        }
        return total;
    }

    // 매수 비용 / 매도 금액 배수: 독수리 타법 2배, 0.5배속 2배 (둘 다 있으면 4배)
    private double tradeMultiplier() {
        double multiplier = 1;
        if (inventory.has(ItemType.EAGLE_TYPING)) multiplier *= 2;
        if (inventory.has(ItemType.SPEED_HALF)) multiplier *= 2;
        return multiplier;
    }

    // ===================== 아이템 =====================

    // 상점에서 아이템을 뽑았을 때: 유지 아이템은 바로 효과 적용
    private void onItemGained(ItemType item) {
        applyPermanentItems();
        gui.getItemBar().refresh();
    }

    // 유지 아이템 효과 반영: 게임 속도(2배속/0.5배속), 독수리 타법(10주/100주 버튼 막기)
    private void applyPermanentItems() {
        double newSpeed = 1.0;
        if (inventory.has(ItemType.SPEED_2X)) newSpeed = 2.0;
        if (inventory.has(ItemType.SPEED_HALF)) newSpeed = 0.5;
        setGameSpeed(newSpeed);
        gui.setBulkTradeEnabled(!inventory.has(ItemType.EAGLE_TYPING));
    }

    // 현재 속도에서의 주가 갱신 간격(ms)
    private int marketDelay() {
        return (int) Math.round(UPDATE_INTERVAL / speed);
    }

    // 게임 속도 변경: 주가 갱신 간격, 금리 발표 간격, 실적 발표 간격 (뉴스 간격은 그대로)
    private void setGameSpeed(double newSpeed) {
        if (newSpeed == speed) {
            return;
        }
        speed = newSpeed;
        if (marketTimer != null) {
            marketTimer.setDelay(marketDelay());
            marketTimer.setInitialDelay(marketDelay());
        }
        rate.setSpeed(speed);
        if (news != null) news.setEarningsSpeed(speed);
    }

    // 게임오버: 아이템, 아이템 효과, 속도 모두 처음으로
    private void resetItems() {
        inventory.reset();
        effects.clear();
        releaseAllHolds();
        applyPermanentItems();
        gui.setBlind(false);
        gui.getItemBar().refresh();
    }

    // 지속 효과 시작. 뉴스/금리/실적을 멈추는 아이템(스톱워치, 소주, 빨간약, 파란약)이면 멈춤도 같이 걺
    private void startEffect(ItemType item, boolean holdEvents) {
        effects.start(item);
        if (holdEvents && holdingEffects.add(item)) {
            if (news != null) news.hold();
            rate.hold();
        }
    }

    // 0.25초마다: 끝난 효과가 걸어 둔 멈춤을 풀고, 소주 가림막과 아이템 칸 갱신
    private void updateItemEffects() {
        for (ItemType item : EnumSet.copyOf(holdingEffects)) {
            if (!effects.isActive(item)) {
                holdingEffects.remove(item);
                if (news != null) news.release();
                rate.release();
            }
        }
        boolean drunk = effects.isActive(ItemType.SOJU);
        if (gui.isBlind() != drunk) {
            gui.setBlind(drunk);
            refreshScreen();
        }
        gui.getItemBar().refresh();
    }

    // 걸어 둔 멈춤 전부 풀기
    private void releaseAllHolds() {
        for (int i = 0; i < holdingEffects.size(); i++) {
            if (news != null) news.release();
            rate.release();
        }
        holdingEffects.clear();
    }

    // 아이템 칸 우클릭: 1회용 아이템 사용
    private void useItem(ItemType item) {
        ItemBar bar = gui.getItemBar();
        if (!gameStarted || !inventory.has(item)) {
            return;
        }
        if (item.isPermanent()) {
            bar.showMessage(item.getDisplayName() + ": 가지고 있는 동안 계속 적용됩니다.");
            return;
        }
        if (inventory.isUsed(item)) {
            bar.showMessage("이미 사용한 아이템입니다.");
            return;
        }
        if (item.getKind() == ItemType.Kind.AUTO) {
            bar.showMessage(item.getDisplayName() + "은(는) 게임 오버 직전에 자동으로 사용됩니다.");
            return;
        }
        // 효과 적용. null 이면 이번엔 사용하지 않음 (안내 문구는 applyItem 안에서 띄움)
        String result = applyItem(item);
        if (result == null) {
            return;
        }
        inventory.markUsed(item);
        bar.showMessage(result);
        bar.refresh();
        refreshScreen();
    }

    // 아이템별 효과. 사용했으면 안내 문구, 사용하지 않았으면 null
    private String applyItem(ItemType item) {
        ItemBar bar = gui.getItemBar();
        String name = item.getDisplayName();
        switch (item) {
            case COFFEE:
                setStockPrice(selectedStock, selectedStock.price * 1.02);
                return name + ": " + selectedStock.name + " +2%";
            case TROJAN_HORSE:
                setStockPrice(selectedStock, selectedStock.price * 0.95);
                return name + ": " + selectedStock.name + " -5%";
            case FLIPPER:
                flipAllStocks();
                return name + ": 모든 주식이 뒤집혔습니다!";
            case BLACK_CARD:
                addFreeShares(selectedStock, 10);
                return name + ": " + selectedStock.name + " +10주";
            case FRUIT_BASKET:
                for (Stock stock : stocks) {
                    addFreeShares(stock, 10);
                }
                return name + ": 모든 주식 +10주";
            case PERFUME: {
                // 10회 변동하기 전 가격 (기록이 모자라면 가장 오래된 가격)
                int index = Math.max(0, selectedStock.priceHistory.size() - 1 - 10);
                setStockPrice(selectedStock, selectedStock.priceHistory.get(index));
                return name + ": " + selectedStock.name + "이(가) 10회 전 가격으로 돌아갔습니다.";
            }
            case CREAM_BREAD:
            case PINEAPPLE_PIZZA:
                return name + ": " + item.getDescription();
            case RESIGNATION:
                if (rank == 0) {
                    bar.showMessage("이미 사원입니다.");
                    return null;
                }
                resign();
                return name + ": 사원으로 돌아갔습니다.";
            case BITCOIN:
                return playBitcoin();
            case CHATGPT:
                return showNextNews();
            case FOUR_LEAF_CLOVER:
            case POT:
            case KEYCAP_KEYRING:
            case TEDDY_BEAR:
                startEffect(item, false);
                return name + ": " + (item.getDurationMillis() / 1000) + "초간 효과 적용";
            case STOPWATCH:
                startEffect(item, true);
                return name + ": 5초간 시간이 멈춥니다.";
            case SOJU:
                startEffect(item, true);
                gui.setBlind(true);
                return name + ": 10초간 변동률 3배!";
            case RED_PILL:
            case BLUE_PILL: {
                ItemType other = (item == ItemType.RED_PILL) ? ItemType.BLUE_PILL : ItemType.RED_PILL;
                if (effects.isActive(other)) {
                    bar.showMessage(other.getDisplayName() + " 효과가 끝난 뒤에 사용할 수 있습니다.");
                    return null;
                }
                startEffect(item, true);
                return name + ": 10초간 주식이 " + (item == ItemType.RED_PILL ? "떨어지지" : "오르지") + " 않습니다.";
            }
            case GINKGO_LEAF:
                if (!rate.triggerNow()) {
                    bar.showMessage("이미 금리 발표 중입니다.");
                    return null;
                }
                return name + ": 금리가 발표됩니다!";
            case MAPLE_SYRUP:
                if (news == null) {
                    return null;
                }
                news.triggerEarningsNow();
                return name + ": 실적이 발표됩니다!";
            default:
                return null;
        }
    }

    // 황금 뒤집개: 모든 주식의 최근 기록을 평균 기준으로 위아래 반전
    private void flipAllStocks() {
        for (Stock stock : stocks) {
            double average = historyAverage(stock);
            for (int i = 0; i < stock.priceHistory.size(); i++) {
                double flipped = Math.max(100, Math.round(2 * average - stock.priceHistory.get(i)));
                stock.priceHistory.set(i, flipped);
            }
            stock.price = stock.priceHistory.get(stock.priceHistory.size() - 1);
            updateChangeRate(stock);
        }
    }

    // 공짜 주식 추가 (블랙카드, 과일바구니). 돈을 안 냈으므로 평균 매수가는 그만큼 내려감
    private void addFreeShares(Stock stock, int count) {
        double paid = stock.averageBuyPrice * stock.ownedShares;
        stock.ownedShares += count;
        stock.averageBuyPrice = paid / stock.ownedShares;
    }

    // 보유 주식 전부 정리하고 주가 기록 초기화 (승진, 게임오버, 사직서)
    private void clearHoldings() {
        for (Stock stock : stocks) {
            stock.ownedShares = 0;
            stock.averageBuyPrice = 0;
            stock.priceHistory.clear();
            stock.priceHistory.add(stock.price);
            updateChangeRate(stock);
        }
    }

    // 사직서: 사원으로. 아이템, 스탯 강화, 남은 강화 자금은 그대로. 주식과 현금은 사원 시작 상태로
    private void resign() {
        rank = 0;
        copyStart = startMoney;
        copyTarget = targetMoney;
        copyOver = overMoney;
        clearHoldings();
        money = startMoney;
        refreshScreen();
    }

    // 게임을 잠깐 멈추고 창(입력/안내)을 띄운 뒤 다시 이어감
    private void runPaused(Runnable dialogs) {
        if (!gameStarted) {
            dialogs.run();
            return;
        }
        gameStarted = false;
        if (marketTimer != null) {
            marketTimer.stop();
        }
        if (news != null) news.pause();
        rate.pause();
        effects.pause();
        try {
            dialogs.run();
        } finally {
            resumeGame();
        }
    }

    // 비트코인: 최대 100만원(보유 현금 이내)을 걸고 50% 확률로 2배 / 전부 잃음. 취소하면 사용 안 함
    private String playBitcoin() {
        long max = (long) Math.min(1_000_000, Math.floor(money));
        if (max < 1) {
            gui.getItemBar().showMessage("걸 수 있는 현금이 없습니다.");
            return null;
        }
        final String[] result = { null };
        runPaused(() -> {
            while (true) {
                String input = JOptionPane.showInputDialog(this,
                        String.format("얼마를 걸까요? (1원 ~ %,d원)%n50%% 확률로 2배로 돌려받거나, 모두 잃습니다.", max),
                        "비트코인", JOptionPane.QUESTION_MESSAGE);
                if (input == null) {
                    return; // 취소: 아이템을 쓰지 않음
                }
                long bet;
                try {
                    bet = Long.parseLong(input.replace(",", "").replace("원", "").trim());
                } catch (NumberFormatException e) {
                    JOptionPane.showMessageDialog(this, "숫자만 입력해 주세요.", "비트코인", JOptionPane.WARNING_MESSAGE);
                    continue;
                }
                if (bet < 1 || bet > max) {
                    JOptionPane.showMessageDialog(this, String.format("1원 ~ %,d원 사이로 입력해 주세요.", max),
                            "비트코인", JOptionPane.WARNING_MESSAGE);
                    continue;
                }
                result[0] = resolveBitcoin(bet, random.nextBoolean());
                JOptionPane.showMessageDialog(this, result[0], "비트코인", JOptionPane.INFORMATION_MESSAGE);
                return;
            }
        });
        return result[0];
    }

    // 비트코인 결과 반영
    private String resolveBitcoin(long bet, boolean win) {
        if (win) {
            money += bet;
            return String.format("비트코인 떡상! %,d원을 돌려받았습니다. (+%,d원)", bet * 2, bet);
        }
        money -= bet;
        return String.format("비트코인 떡락... %,d원을 모두 잃었습니다.", bet);
    }

    // 챗지피티: 다음에 뜰 뉴스를 미리 보여줌 (다음 뉴스는 이 기사 그대로 뜸)
    private String showNextNews() {
        if (news == null) {
            return null;
        }
        NewsArticle next = news.peekNextNews();
        long remain = news.getNewsRemainingMillis();
        String when = remain >= 0 ? String.format("약 %d초 뒤에 뜹니다.", (remain + 999) / 1000) : "지금 뉴스가 닫히면 다음으로 뜹니다.";
        String body = next.getBody().replace("&", "&amp;").replace("<", "&lt;").replace("\n", "<br>");
        String html = "<html><body style='width:360px'>"
                + "<b>다음 뉴스를 알려드릴게요!</b> (" + when + ")<br><br>"
                + "<b style='font-size:13px'>" + next.getTitle().replace("<", "&lt;") + "</b><br><br>"
                + body + "</body></html>";
        Icon icon = new ImageIcon(ItemBar.loadImage(ItemType.CHATGPT.getImageKey()).getScaledInstance(64, 64, java.awt.Image.SCALE_SMOOTH));
        runPaused(() -> JOptionPane.showMessageDialog(this, html, "챗지피티", JOptionPane.INFORMATION_MESSAGE, icon));
        return ItemType.CHATGPT.getDisplayName() + ": 다음 뉴스를 미리 봤습니다.";
    }

    // 주식 데이터 클래스 -> Main.Stock으로 이동
    //기존 private 필드는 package-private으로 변경

    // 프로그램 실행
    public static void main(String[] args) {

    SwingUtilities.invokeLater(() -> {

        Main app = new Main();

        app.setVisible(true);

    });
    }
}

