package Main;

import java.util.ArrayList;
import java.util.List;

// 주식 데이터 클래스
public class Stock {
    public final String stockCode;
    public final String name;
    public final int id; // 기업 코드
    double price; // 주식 가격
    double changeRate; // 변동률
    int ownedShares = 0; // 보유 주식 수
    double averageBuyPrice = 0; // 1주 평균 매수가
    double newsChange = 0; // 뉴스 변동률
    int newsTicksLeft = 0; // 뉴스 효과가 남은 주가 갱신 횟수

    final List<Double> priceHistory =
            new ArrayList<>();

    Stock(String stockCode, String name, double initialPrice, int id) { // 생성자
        this.stockCode = stockCode;
        this.name = name;
        this.price = initialPrice;
        this.id = id;
        this.changeRate = 0.0;
        priceHistory.add(initialPrice);
    }
}
