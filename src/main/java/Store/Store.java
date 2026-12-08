package Store;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

//버프 구매시 DB에 추가, 플레이어 자금 감소 로직
//아이템 구매시 DB에 추가, 플레이어 자금 감소 로직
//상점 진입시 현재 보유한 아이템, 버프 로드 -> StoreLoad
//상점에서 특정 버프/아이템을 구매하면 해당 ID를 가져와 DB에서 수정

//로직 설계
//구매 버튼 클릭시 checkMoney() 실행. 상품 가격과 플레이어 자금을 비교하여 구매 가능하면 true, 아니면 false
//판매 버튼 클릭시 상품 id를 가져와 해당 id와 일치하는 active 확인. active 값에 따라 true/false 변환하여 반환

public class Store {
    boolean checkMoney(Connection con, int price) { //플레이어 자금 확인
        String sql = "SELECT user_money FROM player WHERE id = 1";
        try(Statement stmt = con.createStatement(); ResultSet rs = stmt.executeQuery(sql)) {
            if(rs.next())
                return rs.getInt("user_money") >= price;
        } catch (SQLException e) {
            System.err.println("[잔액 조회 중 오류] : " + e.getMessage());
        }
        return false;
    }
    boolean checkBuff(Connection con, int id) { //버프 보유 여부 확인
        String sql = "SELECT active FROM buff WHERE id = ";
        return false;
    }
    boolean checkItem(Connection con, int id) { //아이템 보유 여부 확인, 미구현
        return false;
    }

    //**GUI. 아래 메소드에서 반환되는 boolean 값은 GUI에서 적절한 메시지로 변환하여 직접 표시
    boolean buffBuy() {
        return false;
    }
    boolean buffSell() {
        return false;
    }
    boolean itemBuy() {
        return false;
    }
    boolean itemSell() {
        return false;
    }
}
