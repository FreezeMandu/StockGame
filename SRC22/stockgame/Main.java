package stockgame;

import javax.swing.*;
import java.awt.event.ActionEvent;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import stockgame.news.*;
import java.util.HashMap;
import java.util.Map;

public class Main extends JFrame {
    private static final int UPDATE_INTERVAL = 2000;
    private static final int MAX_HISTORY = 60;

    // 주식 데이터
    private final List<Stock> stocks = new ArrayList<>();
    private final Random random = new Random();
    private Stock selectedStock;
    private Map<String, Double> pendingNewsChanges = new HashMap<>();

    // 초기 자금
    private double money = 10000000;
    // 뉴스 변동률과 지속 시간
    private double newsChange = 0;
    private long newsEndTime = 0;

    // GUI 화면 객체
    private stockgame.GUI.GUI gui;
    
    public void applyNewsChange(PriceChange change) { // 뉴스 변동률
        for (Stock stock : stocks) {
            if (change.getStockCodes().contains(stock.stockCode)) {
                stock.newsChange = change.getChangePercent(stock.stockCode);
                stock.newsEndTime = System.currentTimeMillis() + 20000; // 20초 지속
            }
        }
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

        // GUI 객체 생성
        // 이벤트가 발생하면 Main의 메서드가 실행되도록 연결
        gui = new stockgame.GUI.GUI(
                stockNames,
                this::changeSelectedStock,
                this::buyStock,
                this::sellStock
        );

        // GUI를 메인 화면으로 설정
        setContentPane(gui);

        // 처음 화면 정보 표시
        refreshScreen();

        // 일정 시간마다 주가 갱신
        Timer timer = new Timer(
                UPDATE_INTERVAL,
                this::updateMarket
        );

        timer.setInitialDelay(2000);
        timer.start();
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
                selectedStock.price,
                selectedStock.changeRate,
                selectedStock.ownedShares,
                selectedStock.averageBuyPrice,
                money,
                calculateTotalAsset()
        );

        // 전체 종목 목록에 전달할 데이터 생성
        List<stockgame.GUI.GUI.StockView> stockViews = new ArrayList<>();
        for (Stock stock : stocks) {
            stockViews.add(
                    new stockgame.GUI.GUI.StockView(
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
        private double price; // 주식 수
        private double changeRate; // 변동률
        private int ownedShares = 0; // 종목 주식 가격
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
    	// 주식 프로그램 실행
        SwingUtilities.invokeLater(() -> {
            Main app = new Main();
            app.setVisible(true);
            // 뉴스 실행
            Thread newsThread = new Thread(() -> {
                try {
                    NewsDemo.main_news(
                        new String[]{"--popup"},
                        change -> SwingUtilities.invokeLater(
                            () -> app.applyNewsChange(change)
                        )
                    );
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
            newsThread.start();
        });
    }
}
