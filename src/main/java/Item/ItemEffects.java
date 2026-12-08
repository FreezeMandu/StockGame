package Item;

import java.util.EnumMap;
import java.util.Map;

// 일정 시간 동안 지속되는 아이템 효과(10초, 5초 등)의 남은 시간 관리.
// 게임 시계 기준이라 게임이 멈춰 있는 동안(일시정지, 상점, 승진 화면 등)은 남은 시간도 멈춤.
public final class ItemEffects {

    private final Map<ItemType, Long> endTimes = new EnumMap<>(ItemType.class); // 효과가 끝나는 게임 시각
    private long elapsed = 0;       // 지금까지 흐른 게임 시간(ms) (멈춘 시간 제외)
    private long runningSince = 0;  // 흐르기 시작한 실제 시각. 0 이면 멈춘 상태 (게임 시작 전에는 멈춤)

    // 게임 시계 멈춤
    public void pause() {
        if (runningSince != 0) {
            elapsed += System.currentTimeMillis() - runningSince;
            runningSince = 0;
        }
    }

    // 게임 시계 다시 흐름
    public void resume() {
        if (runningSince == 0) {
            runningSince = System.currentTimeMillis();
        }
    }

    // 현재 게임 시각(ms)
    public long now() {
        return elapsed + (runningSince == 0 ? 0 : System.currentTimeMillis() - runningSince);
    }

    // 효과 시작 (아이템에 정해진 지속 시간만큼)
    public void start(ItemType type) {
        endTimes.put(type, now() + type.getDurationMillis());
    }

    // 효과가 지금 적용 중인지
    public boolean isActive(ItemType type) {
        Long end = endTimes.get(type);
        return end != null && now() < end;
    }

    // 효과 남은 시간(ms). 적용 중이 아니면 0
    public long remainingMillis(ItemType type) {
        Long end = endTimes.get(type);
        return end == null ? 0 : Math.max(0, end - now());
    }

    // 모든 효과 끝냄 (게임오버)
    public void clear() {
        endTimes.clear();
    }
}
