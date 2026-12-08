//package stockgame;

import javax.swing.*;

import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import Item.*;
import Event.*;
import GUIPack.*;
import Store.StatShop;
import News.*;
import java.util.HashMap;
import java.util.Map;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class Main extends JFrame {
    private static final int UPDATE_INTERVAL = 2000;
    private static final int MAX_HISTORY = 60;

    // 주식 데이터
    private final List<Stock> stocks = new ArrayList<>();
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
    // 아이템 관리 객체
    private ItemManager items;
    // 스탯 상점 (아이템은 개편 예정이라 상점에서 잠시 뺌)
    private StatShop stats;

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
                stock.newsEndTime = System.currentTimeMillis() + 20000; // 20초 지속
            }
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

    // 생성자
    public Main() {

        // 주식 종목 생성
        createStocks();

        // 아이템 등록 (뉴스 시스템과 같은 ItemManager 를 공유해야 아이템 효과가 뉴스에 반영됨)
        items = new ItemManager();
        items.register(new four_leaf_clover());
        items.register(new ice_americano());
        // 스탯 상점. 사원 강화 자금으로 시작
        stats = new StatShop();
        stats.setFundsForRank(rank);

        // 첫 번째 종목 선택
        selectedStock = stocks.get(0);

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
            this::openShop
    );

    // 시작 화면 생성
    startScreen = new StartScreen(this::startGame);

    // 처음에는 시작 화면 표시
    setContentPane(startScreen);

    // ESC 키 입력 설정
    getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(
            KeyStroke.getKeyStroke("ESCAPE"),
            "pauseMenu"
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
            // 최근 주식기록 삭제
            for (Stock stock : stocks) { 
            	stock.ownedShares = 0;
            	stock.averageBuyPrice = 0;
            	stock.priceHistory.clear(); 
            	stock.priceHistory.add(stock.price);
            }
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
        // 엔딩 화면 표시
        endingScreen = new Ending();
        setContentPane(endingScreen);
        revalidate();
        repaint();
    }
    
    // 게임오버 조건 확인
    private void checkGameover() {
        // 목표금액 달성 시
        if (calculateTotalAsset() <= copyOver) {
        	// 일시정지
            gameStarted = false;
            if (marketTimer != null) {
                marketTimer.stop();
            }
            if (news != null) news.pause();
            rate.pause();
            // 직급 초기화
            rank = 0;
            open = false;
            // 시작 자금 초기화
            copyStart = startMoney;
            // 목표 금액 초기화
            copyTarget = targetMoney;
            // 게임오버 금액 초기화
            copyOver = overMoney;
            // 최근 주식기록 삭제
            for (Stock stock : stocks) { 
            	stock.ownedShares = 0;
            	stock.averageBuyPrice = 0;
            	stock.priceHistory.clear(); 
            	stock.priceHistory.add(stock.price);
            }
            // 강화한 스탯과 강화 자금 초기화 (사원 금액으로)
            stats.resetAll();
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
        marketTimer.start();
        // 금리 발표 시간 흐르기 시작
        rate.resume();

        // 뉴스 시스템: 처음엔 시작, 메인 메뉴에서 다시 들어오면 이어서 진행
        if (!newsStarted) {
            newsStarted = true;
            news = new News(new NewsConfig(), items);
            news.start(change -> SwingUtilities.invokeLater(() -> applyNewsChange(change)));
        } else {
            news.resume();
        }
        // 금리 이벤트와 뉴스 시스템 연결
        rate.setNewsControl(
            () -> {
                if (news != null) {
                    news.pause();
                }
            },
            () -> {
                if (news != null) {
                    news.resume();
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

        // GUI에 일시정지 메뉴 표시 요청
        gui.showPauseMenu(
                this,
                this::resumeGame,
                this::showMenu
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

        // 강화는 직급별 강화 자금으로 함 (주식 거래 현금 money 와 별개)
        ShopDialog.show(
                this,
                stats,
                this::refreshScreen
        );

        resumeGame();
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

        // 시작 화면 표시
        setContentPane(startScreen);
        revalidate();
        repaint();
    }

    // 주식 종목 생성
    private void createStocks() {
        stocks.add(new Stock("SS","칠성 전자", 80000));
        stocks.add(new Stock("KT","KC 통신사", 72000));
        stocks.add(new Stock("LG","RG 전자제품", 38000));
        stocks.add(new Stock("NX","낙슨", 61000));
        stocks.add(new Stock("HD","형대 자동차", 44000));
        stocks.add(new Stock("BS","봉산은행", 53000));
        stocks.add(new Stock("HH","일화생명", 41000));
        stocks.add(new Stock("CP","쿠방", 65000));
        stocks.add(new Stock("KK","가가오톡", 25000));
        stocks.add(new Stock("NS","눙심", 35000));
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
        	double changeRate = minChange + random.nextDouble() * (maxChange - minChange);
        	// 뉴스 효과가 아직 지속 중인지 확인
        	double newsChange = 0;
        	if (System.currentTimeMillis() < stock.newsEndTime) {
        	    newsChange = stock.newsChange;
        	}
        	newsChange = (random.nextDouble() * newsChange);
        	// 금리 변동률 강화 스탯만큼 금리 효과가 커짐 (+, - 모두)
        	double rateChange = rate.getRateChange() * stats.getRateMultiplier();
        	double totalChange = changeRate + newsChange + rateChange;
        	// 주가 변동
        	stock.price *= (1 + totalChange / 100.0);

            // 주가가 100원 아래로 내려가지 않도록 제한
            stock.price = Math.max(100, Math.round(stock.price));
            // 현재 가격 기록
            stock.priceHistory.add(stock.price);
            // 최근 60개 가격만 유지
            if (stock.priceHistory.size() > MAX_HISTORY) {
                stock.priceHistory.remove(0);
            }
            // 최근 가격 평균 계산
            double sum = 0;
            for (double price : stock.priceHistory) {
                sum += price;
            }
            double average =
                    sum / stock.priceHistory.size();
            // 현재 가격과 평균 가격의 차이를 백분율로 계산
            stock.changeRate =
                    ((stock.price - average) / average) * 100.0;
        }
    }

    // 실적 발표 / 금리 변동까지 남은 시간 표시 갱신
    private void refreshCountdown() {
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
        // 구매에 필요한 금액
        double totalPrice = selectedStock.price * quantity;
        // 보유 현금 확인
        if (money < totalPrice) {
            int i = (int) (money / selectedStock.price);
            if (i < 1) {
                return;
            }
            quantity = i;
            totalPrice = i * selectedStock.price;
        }
        // 기존 보유 주식의 총 매수 금액
        double oldTotal =
                selectedStock.averageBuyPrice
                        * selectedStock.ownedShares;
        // 기존 주식과 새로 구매하는 주식의 금액 합산
        double newTotal = oldTotal + totalPrice;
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
        // 보유 수량 확인
        if (selectedStock.ownedShares < quantity) {
            if (selectedStock.ownedShares == 0) {
                return;
            }
            // 보유한만큼 매도
            quantity = selectedStock.ownedShares;
        }
        // 판매 금액 계산
        double totalPrice =
                selectedStock.price * quantity;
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
        // 모든 종목의 보유 주식 가치 계산
        for (Stock stock : stocks) {
            total += stock.price * stock.ownedShares;
        }
        return total;
    }

    // 주식 데이터 클래스
    private static class Stock {
        private final String stockCode;
        private final String name;
        private double price; // 주식 가격
        private double changeRate; // 변동률
        private int ownedShares = 0; // 보유 주식 수
        private double averageBuyPrice = 0; // 1주 평균 매수가
        private double newsChange = 0; // 뉴스 변동률
        private long newsEndTime = 0; // 뉴스 지속시간

        private final List<Double> priceHistory =
                new ArrayList<>();

        private Stock(String stockCode, String name, double initialPrice) { // 생성자
            this.stockCode = stockCode;
            this.name = name;
            this.price = initialPrice;
            this.changeRate = 0.0;
            priceHistory.add(initialPrice);
        }
    }

    // 프로그램 실행
    public static void main(String[] args) {

    SwingUtilities.invokeLater(() -> {

        Main app = new Main();

        app.setVisible(true);

    });
    }
}

