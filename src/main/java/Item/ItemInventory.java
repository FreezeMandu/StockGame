package Item;

import DB.DBurl;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

// 보유 아이템과 뽑기. 보유/사용 여부는 DB item 테이블에 저장 (id = ItemType 이름, get = 보유, used = 사용)
// - 한 번 나온 아이템은 다시 나오지 않음
// - 2배속과 0.5배속은 하나가 나오면 나머지 하나는 더 이상 나오지 않음
// - 뽑을 아이템이 남지 않으면 뽑기 불가
// - 승진해도 유지, 게임오버하면 reset() 으로 처음부터
public final class ItemInventory {

    // 뽑기 1회 가격 (원). 스탯 강화와 같은 강화 자금으로 지불
    public static final long GACHA_PRICE = 300_000;

    private final Random random = new Random();

    // 보유 아이템. 읽기 전용
    // shortcut: 뽑은 순서가 아니라 ItemType 선언 순서로 반환, 뽑은 순서가 필요하면 순번 칼럼 추가
    public List<ItemType> getOwned() {
        List<ItemType> owned = new ArrayList<>();
        try (Connection conn = DriverManager.getConnection(DBurl.DB_URL);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT id FROM item WHERE get = 1")) {
            while (rs.next()) {
                try {
                    owned.add(ItemType.valueOf(rs.getString("id")));
                } catch (IllegalArgumentException e) {
                    System.err.println("[아이템 테이블] ItemType 에 없는 id 무시: " + rs.getString("id"));
                }
            }
        } catch (SQLException e) {
            System.err.println("[아이템 테이블 로딩 오류] : " + e.getMessage());
        }
        Collections.sort(owned); // enum 선언 순서
        return Collections.unmodifiableList(owned);
    }

    public boolean has(ItemType type) {
        return readFlag(type, "get");
    }

    public boolean isUsed(ItemType type) {
        return readFlag(type, "used");
    }

    // 보유 중이고 아직 안 쓴 1회용 아이템인지
    public boolean isUsable(ItemType type) {
        return has(type) && !type.isPermanent() && !isUsed(type);
    }

    // 1회용 아이템 사용 처리 (반투명 표시)
    public void markUsed(ItemType type) {
        if (has(type) && !type.isPermanent()) {
            update("UPDATE item SET used = 1 WHERE id = '" + type.name() + "'");
        }
    }

    // 지금 뽑을 수 있는 아이템 목록
    public List<ItemType> getDrawPool() {
        List<ItemType> owned = getOwned(); // DB 를 한 번만 읽고 아래에서 재사용
        List<ItemType> pool = new ArrayList<>();
        for (ItemType type : ItemType.values()) {
            if (owned.contains(type)) continue;
            // 2배속과 0.5배속은 둘 중 하나만
            if (type == ItemType.SPEED_2X && owned.contains(ItemType.SPEED_HALF)) continue;
            if (type == ItemType.SPEED_HALF && owned.contains(ItemType.SPEED_2X)) continue;
            pool.add(type);
        }
        return pool;
    }

    public boolean canDraw() {
        return !getDrawPool().isEmpty();
    }

    // 랜덤으로 하나 뽑아서 보유 목록에 추가. 뽑을 게 없거나 DB 저장에 실패하면 null
    public ItemType draw() {
        List<ItemType> pool = getDrawPool();
        if (pool.isEmpty()) return null;
        ItemType type = pool.get(random.nextInt(pool.size()));
        return setOwned(type) ? type : null;
    }

    // 테스트/디버그용: 특정 아이템을 바로 얻음 (이미 있으면 무시)
    public void give(ItemType type) {
        if (!has(type)) setOwned(type);
    }

    // 게임오버: 아이템 전부 초기화
    public void reset() {
        update("UPDATE item SET get = 0, used = 0");
    }

    // 보유 처리. DB 에 행이 없는 새 아이템이면 행을 만들어 저장. 성공하면 true
    private boolean setOwned(ItemType type) {
        return update("INSERT INTO item (id, get) VALUES ('" + type.name() + "', 1) "
                + "ON CONFLICT(id) DO UPDATE SET get = 1");
    }

    // item 테이블에서 해당 아이템의 0/1 칼럼(get, used) 값을 읽음. 행이 없거나 오류면 false
    private boolean readFlag(ItemType type, String column) {
        try (Connection conn = DriverManager.getConnection(DBurl.DB_URL);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(
                     "SELECT " + column + " FROM item WHERE id = '" + type.name() + "'")) {
            return rs.next() && rs.getInt(1) == 1;
        } catch (SQLException e) {
            System.err.println("[아이템 테이블 로딩 오류] : " + e.getMessage());
            return false;
        }
    }

    // 변경 SQL 실행. 한 행 이상 바뀌면 true
    private boolean update(String sql) {
        try (Connection conn = DriverManager.getConnection(DBurl.DB_URL);
             Statement stmt = conn.createStatement()) {
            return stmt.executeUpdate(sql) > 0;
        } catch (SQLException e) {
            System.err.println("[아이템 테이블 저장 오류] : " + e.getMessage());
            return false;
        }
    }
}
