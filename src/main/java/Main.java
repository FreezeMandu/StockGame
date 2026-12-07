//package stockgame;

import javax.swing.*;

import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import Item.*;
import Event.*;
import GUIPack.*;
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
    // 뉴스 시스템 객체
    private NewsService newsService;
    // 아이템 관리 객체
    private ItemManager items;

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
    
    // 오프닝 여부
    private boolean open = false;
    // GUI 화면 객체
    private GUI gui;

    public void applyNewsChange(PriceChange change) { // 뉴스 변동률
        for (Stock stock : stocks) {
            if (change.getStockCodes().contains(stock.stockCode)) {
                stock.newsChange = change.getChangePercent(stock.stockCode);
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
            this::sellStock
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
        
    }
    
    // 승진 조건 확인
    private void checkPromotion() {
        // 목표금액 달성 시
        if (money >= copyTarget) {
            // 더 이상 직급이 없다면 엔딩
            if (rank >= rankNames.length - 1) {
            	endingScreen = new Ending();
                setContentPane(endingScreen);
            }
            // 직급 상승
            rank++;
            // 승진한 직급 이름을 미리 저장
            String newRank = rankNames[rank];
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
            // 승진 창 표시
            promotion = new Promotion(this::resumeGame, newRank);
            setContentPane(promotion);
        }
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
            // 현금을 시작 금액으로 초기화
            money = startMoney;
            // 화면 갱신
            refreshScreen();
            // 게임오버 표시
            overScreen = new Gameover(this::showMenu);
            setContentPane(overScreen);
        }
    }
    
 // 뉴스 시스템 실행
    private void startNewsSystem() {
        // 뉴스 폴더 경로 및 시간 설정
        NewsConfig config = new NewsConfig()
                .newsDirectory(java.nio.file.Paths.get("news"))
                .initialDelaySeconds(10) // 초기 지연
                .intervalSeconds(30) // 간격
                .followUpDelaySeconds(10) // 팔로우업 지연
                .autoCloseSeconds(10); // 자동 닫힘

        try {
            // 뉴스 데이터 불러오기
            List<NewsEvent> events =
                    NewsRepository.load(config.getNewsDirectory());
            System.out.println("뉴스 " + events.size() + "건 로드 완료");

            // 아이템 관리 객체 생성
            items = new ItemManager();

            items.register(new four_leaf_clover());
            items.register(new ice_americano());

            // 기존 NewsDemo와 동일하게 두 아이템 보유 처리
            items.setOwned("four_leaf_clover", true);
            items.setOwned("ice_americano", true);

            // 뉴스 서비스 생성
            newsService = new NewsService(
                    config,
                    events,
                    new SwingNewsPopup(),
                    items
            );

            // 뉴스 변동률을 Main으로 전달
            newsService.addPriceChangeListener(change -> {
                SwingUtilities.invokeLater(() -> {
                    applyNewsChange(change);
                });

            });
            // 뉴스 시스템 시작
            newsService.start();

        } catch (Exception e) {
            e.printStackTrace();
        }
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
                // 게임오버 확인
                checkGameover();
            });
            marketTimer.setInitialDelay(2000);
        }
        marketTimer.start();

     // 뉴스 시스템은 한 번만 실행
        if (!newsStarted) {
            newsStarted = true;
            startNewsSystem();
        }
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

        // GUI에 일시정지 메뉴 표시 요청
        gui.showPauseMenu(
                this,
                this::resumeGame,
                this::showMenu
        );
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
    }

    // 메인 메뉴로 이동
    private void showMenu() {

        gameStarted = false;

        // 주식 시장 정지
        if (marketTimer != null) {
            marketTimer.stop();
        }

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
        	// -2% ~ +2% 랜덤 변동률
        	double changeRate = (random.nextDouble() * 4) - 2;
        	// 뉴스 효과가 아직 지속 중인지 확인
        	double newsChange = 0;
        	if (System.currentTimeMillis() < stock.newsEndTime) {
        	    newsChange = stock.newsChange;
        	}
        	newsChange = (random.nextDouble() * newsChange);
        	double totalChange = changeRate + newsChange;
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

