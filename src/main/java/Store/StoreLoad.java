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
//id-이름 매칭은 Buff.java에서 index 주석 확인

/*
외부 패키지에서 모든 버프를 활성화하고자 할 경우, 반복문 예시

형식: 이 클래스 이름.buff.bufflist[loadActiveBuffs() 정수형 배열].run()

for (int i; i < num.length; i++): StoreLoad.buff.bufflist[num[i]].run()
for-each (int id : num)로 간소화: StoreLoad.buff.bufflist[id].run()

외부 패키지에서 특정 버프를 활성화하고자 할 경우(버프 index 필요)

StoreLoad.buff.bufflist[index].run()
*/

public class StoreLoad {

    Buff buff = new Buff(); //buff 객체 생성

    //버프 초기화/계수 증가
    public void loadBuff() {
        /*다른 패키지에서 버프 계수를 사용하려면 아래 계수를 가져가면 됨.*/
        buff.graphMax = 1.0f; //계수 초기화
        buff.graphMin = 1.0f;
        buff.graphUp = 1.0f;
        buff.graphDown = 1.0f;
        buff.startCrd = 1.0f;
        buff.endCrd = 1.0f;

        //DB, 현재 활성화된 버프 테이블 가져오기
        int[] num = loadActiveBuffs();

        //id-이름 매칭은 Buff.java에서 index 주석 확인
        for (int id : num) {
            buff.bufflist[id].run(); //활성화된 ID와 메소드 배열 인덱스를 매칭시켜 원하는 메소드만 실행
        }
    }

    //보유 버프 추가, id 필요. 버프 활성화와 별개!!
    //성공 시 0, 실패 시 -1 반환. 반환값 필요하면 사용
    public int addBuff(int id) {
        try (Connection conn = DriverManager.getConnection(DBurl.DB_URL);
             Statement stmt = conn.createStatement()) {
             int update = stmt.executeUpdate("UPDATE buff SET active = 1 WHERE id = " + id);
             if (update == 0) {
                 System.err.println("존재하지 않는 버프 ID: " + id);
                 return -1;
             }
             else return 0;
        } catch (SQLException e) {
            System.err.println("[버프 테이블 로딩 오류] : " + e.getMessage());
            return -1;
        }
    }

    //보유 버프 제거, id 필요
    //성공 시 0, 실패 시 -1 반환. 반환값 필요하면 사용
    public int delBuff(int id) {
        try (Connection conn = DriverManager.getConnection(DBurl.DB_URL);
             Statement stmt = conn.createStatement()) {
            int update = stmt.executeUpdate("UPDATE buff SET active = 0 WHERE id = " + id);
            if (update == 0) {
                System.err.println("존재하지 않는 버프 ID: " + id);
                return -1;
            }
            else return 0;

        } catch (SQLException e) {
            System.err.println("[버프 테이블 로딩 오류] : " + e.getMessage());
            return -1;
        }
    }

    // 현재 보유한 버프를 로딩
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
