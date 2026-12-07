package Store;

import DB.DBurl;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

//메인 로딩 클래스. 버프 목록, 아이템 목록, 상점 관련 DB 로드

public class StoreLoad {
    // DB 경로: 프로젝트 루트(작업 디렉터리) 기준 상대경로. Main.dbUrl과 같은 위치
    //static final String DB_URL = "jdbc:sqlite:src/main/java/DB/game.db";

    Buff buff = new Buff();

    //버프 초기화/불러오기
    public void buffLoad() {
        buff.graphMax = 1.0f; //계수 초기화
        buff.graphMin = 1.0f;
        buff.graphUp = 1.0f;
        buff.graphDown = 1.0f;
        buff.startCrd = 1.0f;
        buff.endCrd = 1.0f;

        //DB, 현재 활성화된 버프 테이블 가져오기
        int[] num = loadActiveBuffs();

        //id-이름 매칭은 Buff.java에서 확인
        for (int id : num) {
            buff.bufflist[id - 1].run(); //DB id는 1부터 시작. 활성화된 ID와 메소드 배열 인덱스를 매칭시켜 원하는 메소드만 실행
        }
    }

    // DB buff 테이블에서 활성화(active = 1)된 버프 id 목록을 읽어 반환. 실패하면 빈 배열
    public int[] loadActiveBuffs() {
        List<Integer> ids = new ArrayList<>();
        try (Connection conn = DriverManager.getConnection(DBurl.DB_URL);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT id FROM buff WHERE active = 1 ORDER BY id")) {
            while (rs.next()) {
                int id = rs.getInt("id");
                if (id >= 1 && id <= buff.bufflist.length) { // Buff.bufflist에 없는 id는 무시
                    ids.add(id);
                }
            }
        } catch (SQLException e) {
            System.err.println("[버프 테이블 로딩 오류] : " + e.getMessage());
        }
        return ids.stream().mapToInt(Integer::intValue).toArray();
    }

}
