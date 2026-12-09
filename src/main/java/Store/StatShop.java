package Store;

// 스탯 상점. 스탯 4종의 강화 단계, 강화 가격, 강화 자금, 효과 수치를 담당함. (화면은 GUIPack.ShopDialog 가 그림)
// 강화 단계는 0(미강화) ~ MAX_LEVEL 까지.
// 강화 자금은 주식 거래 돈(현금)과 완전히 별개. 직급마다 정해진 금액을 시작 자금처럼 받음 (setFundsForRank).
//   - 승진: 강화 단계는 유지, 강화 자금은 새 직급 금액으로 다시 채움
//   - 게임오버: resetAll() 로 강화 단계 0, 강화 자금은 사원 금액으로
//
// 가격 바꾸는 곳: 아래 PRICES 표
// 직급별 강화 자금 바꾸는 곳: 아래 RANK_FUNDS 표
// 효과 크기 바꾸는 곳: 아래 BASE_MAX_BONUS_PER_LEVEL, MULTIPLIER_PER_LEVEL
public final class StatShop {

    // 스탯 종류 (화면에 보이는 순서)
    public enum Stat {
        BASE("기본 변동률 강화", "가만히 있을 때 주가의 최대 상승폭(+)이 커집니다. 하락폭(-)은 그대로입니다."),
        NEWS("뉴스 변동률 강화", "뉴스가 뜬 뒤의 주가 변동폭이 +, - 모두 커집니다."),
        RATE("금리 변동률 강화", "금리 발표 뒤의 주가 변동폭이 +, - 모두 커집니다."),
        EARNINGS("실적 변동률 강화", "실적 발표 뒤의 주가 변동폭이 +, - 모두 커집니다.");

        private final String displayName;
        private final String description;

        Stat(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() { return displayName; }
        public String getDescription() { return description; }
    }

    // 최대 강화 횟수
    public static final int MAX_LEVEL = 4;

    // ===== 강화 가격표 (원, 강화 자금으로 지불) =====
    // 한 줄이 스탯 하나이고, 왼쪽부터 +1, +2, +3, +4 로 강화할 때의 가격.
    // 줄 순서는 위 Stat 순서(BASE, NEWS, RATE, EARNINGS)와 같아야 함.
    private static final long[][] PRICES = {
            { 100_000, 200_000, 400_000, 800_000 }, // 기본 변동률 강화
            { 100_000, 200_000, 400_000, 800_000 }, // 뉴스 변동률 강화
            { 100_000, 200_000, 400_000, 800_000 }, // 금리 변동률 강화
            { 100_000, 200_000, 400_000, 800_000 }, // 실적 변동률 강화
    };

    // ===== 직급별 강화 자금 (원) =====
    // Main.Main 의 rankNames 순서(사원, 대리, 과장, 차장, 부장)와 같음. 승진할 때마다 이 금액으로 다시 채워짐
    private static final long[] RANK_FUNDS = {
            500_000,   // 사원
            1_000_000, // 대리
            1_500_000, // 과장
            2_000_000, // 차장
            2_500_000, // 부장
    };

    // ===== 효과 크기 =====
    // 기본 변동률 범위(%). 아무 강화도 없으면 매 갱신마다 -이 값 ~ +이 값 사이에서 랜덤으로 움직임
    public static final double BASE_CHANGE_PERCENT = 2.0;
    // 기본 변동률: 기본 범위는 -2% ~ +2%. 1단계마다 최대값(+)만 이만큼(%p) 올라감. 예) 0.25 -> +4 단계면 -2% ~ +3%
    public static final double BASE_MAX_BONUS_PER_LEVEL = 0.25;
    // 뉴스/금리/실적 변동률: 1단계마다 변동률에 곱하는 배수가 이만큼 커짐. 예) 0.1 -> +4 단계면 1.4배
    public static final double MULTIPLIER_PER_LEVEL = 0.1;

    // 구매 결과. GUI 에서 적절한 문장으로 바꿔서 보여주면 됨.
    public enum Result {
        SUCCESS,          // 강화 성공
        MAX_LEVEL,        // 이미 최대 단계
        NOT_ENOUGH_FUNDS  // 강화 자금 부족
    }

    // 스탯별 현재 강화 단계 (Stat.ordinal() 로 접근)
    private final int[] levels = new int[Stat.values().length];
    // 현재 남은 강화 자금 (주식 거래 현금과 별개)
    private long funds = RANK_FUNDS[0];

    // 현재 남은 강화 자금
    public long getFunds() {
        return funds;
    }

    // 직급에 맞는 강화 자금으로 다시 채움 (게임 시작 / 승진 때). 남아 있던 자금은 새 금액으로 바뀜
    public void setFundsForRank(int rank) {
        int index = Math.max(0, Math.min(rank, RANK_FUNDS.length - 1));
        funds = RANK_FUNDS[index];
    }

    // 강화 자금을 지정한 금액으로 설정 (DB 저장값 불러오기용)
    public void setFunds(long funds) {
        this.funds = Math.max(0, funds);
    }

    // 직급별로 받는 강화 자금 (직급 창 표시용). 범위를 벗어나면 가장 가까운 직급 금액
    public static long fundsForRank(int rank) {
        int index = Math.max(0, Math.min(rank, RANK_FUNDS.length - 1));
        return RANK_FUNDS[index];
    }

    // 현재 강화 단계 (0 ~ MAX_LEVEL)
    public int getLevel(Stat stat) {
        return levels[stat.ordinal()];
    }

    // 강화 단계를 지정한 값으로 설정 (DB 저장값 불러오기용). 0 ~ MAX_LEVEL 범위로 맞춤
    public void setLevel(Stat stat, int level) {
        levels[stat.ordinal()] = Math.max(0, Math.min(level, MAX_LEVEL));
    }

    public boolean isMaxLevel(Stat stat) {
        return getLevel(stat) >= MAX_LEVEL;
    }

    // 다음 단계로 강화할 때의 가격. 이미 최대 단계면 -1
    public long nextPrice(Stat stat) {
        int level = getLevel(stat);
        if (level >= MAX_LEVEL) return -1;
        return PRICES[stat.ordinal()][level];
    }

    // 강화 구매. 성공하면 강화 자금을 빼고 단계를 1 올림. (주식 거래 현금은 건드리지 않음)
    public Result buy(Stat stat) {
        if (isMaxLevel(stat)) {
            return Result.MAX_LEVEL;
        }
        long price = nextPrice(stat);
        if (funds < price) {
            return Result.NOT_ENOUGH_FUNDS;
        }
        funds -= price;
        levels[stat.ordinal()]++;
        return Result.SUCCESS;
    }

    // 관리자 모드(F1) 강화 자금. 테스트용
    public static final long ADMIN_FUNDS = 9_999_999_999_999_999L;

    // 관리자 모드(F1): 강화 자금을 ADMIN_FUNDS 로 채움. 테스트용
    // (승진하면 새 직급 금액으로, 게임오버하면 사원 금액으로 다시 바뀜. 그때는 F1 을 한 번 더 누르면 됨)
    public void setAdminFunds() {
        funds = ADMIN_FUNDS;
    }

    // 강화 자금 사용 (아이템 뽑기 등). 모자라면 false 를 돌려주고 아무것도 안 함
    public boolean spendFunds(long amount) {
        if (amount < 0 || funds < amount) {
            return false;
        }
        funds -= amount;
        return true;
    }

    // 게임오버로 처음부터 다시 시작할 때: 모든 스탯 0 단계, 강화 자금은 사원 금액으로
    public void resetAll() {
        java.util.Arrays.fill(levels, 0);
        setFundsForRank(0);
    }

    // ===== Main.Main 에서 주가 계산할 때 쓰는 값 =====

    // 기본 변동률의 최대값(+)에 더할 값(%p)
    public double getBaseMaxBonus() {
        return getLevel(Stat.BASE) * BASE_MAX_BONUS_PER_LEVEL;
    }

    // 뉴스 변동률에 곱할 배수 (1.0 = 그대로)
    public double getNewsMultiplier() {
        return multiplier(Stat.NEWS);
    }

    // 금리 변동률에 곱할 배수
    public double getRateMultiplier() {
        return multiplier(Stat.RATE);
    }

    // 실적 변동률에 곱할 배수
    public double getEarningsMultiplier() {
        return multiplier(Stat.EARNINGS);
    }

    private double multiplier(Stat stat) {
        return 1.0 + getLevel(stat) * MULTIPLIER_PER_LEVEL;
    }

    // 상점 화면용: 지금 단계 효과 -> 다음 단계 효과 설명. 예) "최대 상승폭 +2.00% → +2.25%"
    public String effectText(Stat stat) {
        int level = getLevel(stat);
        if (stat == Stat.BASE) {
            String now = String.format("+%.2f%%", BASE_CHANGE_PERCENT + level * BASE_MAX_BONUS_PER_LEVEL);
            if (level >= MAX_LEVEL) return "최대 상승폭 " + now + " (최대)";
            return "최대 상승폭 " + now + " → " + String.format("+%.2f%%", BASE_CHANGE_PERCENT + (level + 1) * BASE_MAX_BONUS_PER_LEVEL);
        }
        String now = String.format("%.1f배", 1.0 + level * MULTIPLIER_PER_LEVEL);
        if (level >= MAX_LEVEL) return "변동폭 " + now + " (최대)";
        return "변동폭 " + now + " → " + String.format("%.1f배", 1.0 + (level + 1) * MULTIPLIER_PER_LEVEL);
    }
}
