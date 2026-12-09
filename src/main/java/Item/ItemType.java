package Item;

// 아이템 목록. 이름, 설명, 효과 문구, 이미지, 종류(1회용/유지)를 한곳에 모아 둠.
// 실제 효과는 Main.Main 이 처리함 (주가, 돈, 금리, 뉴스 같은 게임 상태가 Main.Main 에 있으므로).
//
// 이미지: 프로젝트 폴더의 image/items/<imageKey>.png
// 아이템 추가: 여기에 한 줄 추가 + image/items 에 이미지 추가 + Main.Main.useItem() 에 효과 추가
public enum ItemType {

    DOCUMENT("집문서", "최후의 담보.",
            "게임 오버할 시 한번 방지하고 처음 시작 금액만큼 돈을 줍니다.",
            "document", Kind.AUTO, 0),
    COFFEE("커피", "직장인의 필수품.",
            "현재 화면에 있는 주식이 2% 오릅니다.",
            "coffee", Kind.ONE_TIME, 0),
    FLIPPER("황금 뒤집개", "무언가 하고 있음.",
            "모든 주식이 반전됩니다. 뒤집는 기준은 최근 60회 평균입니다.",
            "flipper", Kind.ONE_TIME, 0),
    FOUR_LEAF_CLOVER("네잎클로버", "행운의 상징.",
            "10초간 기본 변동률이 2배가 됩니다.",
            "four_leaf_clover", Kind.ONE_TIME, 10_000),
    TROJAN_HORSE("트로이목마", "악성 바이러스.",
            "현재 화면에 있는 주식이 -5%가 됩니다.",
            "trojan_horse", Kind.ONE_TIME, 0),
    BLACK_CARD("블랙카드", "정식명칭은 아메리칸 익스프레스 센추리온입니다.",
            "현재 화면에 있는 주식 개수가 +10됩니다.",
            "black_card", Kind.ONE_TIME, 0),
    CREAM_BREAD("크림빵", "맛있습니다.",
            "효과 없음",
            "cream_bread", Kind.ONE_TIME, 0),
    PINEAPPLE_PIZZA("파인애플 피자", "맛없습니다.",
            "효과 없음",
            "pineapple_pizza", Kind.ONE_TIME, 0),
    RESIGNATION("사직서", "누구나 품에 안고 있는.",
            "사원으로 돌아갑니다. 대신 아이템과 상점에서 구매한 것은 유지합니다.",
            "resignation", Kind.ONE_TIME, 0),
    BITCOIN("비트코인", "세계 최초의 개방형 암호화폐.",
            "최대 100만원까지 직접 입력하여 걸 수 있습니다. 그 후 50% 확률로 2배로 돌려받거나, 모두 잃습니다.",
            "bitcoin", Kind.ONE_TIME, 0),
    EAGLE_TYPING("독수리 타법", "한화.",
            "지금부터 주식은 +1, -1 개씩만 구매하고 팔 수 있습니다. 대신, 구매할 때 비용이 2배로 적용되고, 판매할 때도 금액이 2배로 적용됩니다.",
            "eagle_typing", Kind.PERMANENT, 0),
    POT("화분", "심신이 안정됩니다.",
            "10초간 최소 기본 변동률이 -1%로 감소합니다.",
            "pot", Kind.ONE_TIME, 10_000),
    KEYCAP_KEYRING("키캡키링", "딸깍!",
            "10초간 최소 기본 변동률이 -1%가 되지만, 최대 기본 변동률도 1%가 됩니다.",
            "keycap_keyring", Kind.ONE_TIME, 10_000),
    CHATGPT("챗지피티", "너 정말 핵심을 찔렀어!",
            "다음 뜰 뉴스를 알려줍니다.",
            "chatgpt", Kind.ONE_TIME, 0),
    STOPWATCH("스톱워치", "아날로그 시계.",
            "5초간 그래프 변동, 금리, 실적 발표, 뉴스 시간이 모두 멈춥니다. 주식은 살 수 있습니다.",
            "stopwatch", Kind.ONE_TIME, 5_000),
    TEDDY_BEAR("인형", "심술꾸러기.",
            "10초간 모든 변동률이 반대가 됩니다.",
            "teddy_bear", Kind.ONE_TIME, 10_000),
    PERFUME("향수", "추억의 향수.",
            "현재 화면에 있는 주식이 10회 변동하기 전 수치로 돌아갑니다.",
            "perfume", Kind.ONE_TIME, 0),
    SPEED_2X("2배속", "빠릅니다.",
            "지금부터 주가 변동, 금리, 실적 발표 모두 2배속이 됩니다.",
            "speed_2x", Kind.PERMANENT, 0),
    SPEED_HALF("0.5배속", "느립니다.",
            "지금부터 주가 변동, 금리, 실적 발표 모두 0.5배속이 됩니다. 대신 구매할 때 비용이 2배가 되고, 판매할 때 금액도 2배가 됩니다.",
            "speed_half", Kind.PERMANENT, 0),
    SOJU("소주", "용기의 물약.",
            "10초간 그래프 변동이 보이지 않습니다. 대신 10초 동안 모든 변동률이 3배가 됩니다. 10초간 금리, 실적 발표, 뉴스는 나타나지 않습니다.",
            "soju", Kind.ONE_TIME, 10_000),
    GINKGO_LEAF("은행잎", "은행 나무.",
            "즉시 금리가 변동됩니다.",
            "ginkgo_leaf", Kind.ONE_TIME, 0),
    MAPLE_SYRUP("메이플시럽", "단풍잎 이야기.",
            "즉시 실적 발표를 합니다.",
            "maple_syrup", Kind.ONE_TIME, 0),
    FRUIT_BASKET("과일바구니", "과일을 한 바구니에 담지 마라.",
            "모든 주식을 +10합니다.",
            "fruit_basket", Kind.ONE_TIME, 0),
    RED_PILL("빨간약", "딸기맛.",
            "10초간 주식이 떨어지지 않습니다. 10초간 뉴스, 금리, 실적 발표는 나타나지 않습니다.",
            "red_pill", Kind.ONE_TIME, 10_000),
    BLUE_PILL("파란약", "소다맛.",
            "10초간 주식이 오르지 않습니다. 10초간 뉴스, 금리, 실적 발표는 나타나지 않습니다.",
            "blue_pill", Kind.ONE_TIME, 10_000);

    // 아이템 종류
    public enum Kind {
        ONE_TIME,   // 1회용: 우클릭으로 사용. 사용하면 반투명으로 칸에 남음
        PERMANENT,  // (유지): 뽑는 순간부터 계속 효과가 적용됨
        AUTO        // 자동 발동 1회용: 조건이 되면 알아서 사용됨 (집문서: 게임오버 직전)
    }

    private final String displayName;  // 게임에 보이는 이름
    private final String description;  // 설명
    private final String effect;       // 효과
    private final String imageKey;     // image/items/<imageKey>.png
    private final Kind kind;
    private final long durationMillis; // 일정 시간 동안 지속되는 효과면 그 시간(ms), 아니면 0

    ItemType(String displayName, String description, String effect, String imageKey, Kind kind, long durationMillis) {
        this.displayName = displayName;
        this.description = description;
        this.effect = effect;
        this.imageKey = imageKey;
        this.kind = kind;
        this.durationMillis = durationMillis;
    }

    public String getDisplayName() { return displayName; }
    public String getDescription() { return description; }
    public String getEffect() { return effect; }
    public String getImageKey() { return imageKey; }
    public Kind getKind() { return kind; }
    public boolean isPermanent() { return kind == Kind.PERMANENT; }
    public long getDurationMillis() { return durationMillis; }
    public boolean isTimed() { return durationMillis > 0; }

    // 화면 이름 (유지 아이템은 이름 뒤에 (유지) 표시)
    public String getTitle() {
        return isPermanent() ? displayName + " (유지)" : displayName;
    }
}
