package News;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;

import Item.ItemManager;

// 뉴스 진행용 클래스
// 흐름: 기사 자동 생성/분석 -> 뉴스창 띄움 + 수치 전달 -> 창이 닫힘(닫기 버튼 또는 자동 닫힘) -> 일정 시간 뒤 다음 뉴스 -> ...
// 일시정지(pause)하면 다음 뉴스까지 남은 시간이 멈추고, 재개(resume)하면 남은 시간부터 이어서 흐름.
//
// 팝업은 한 번에 하나만: 뉴스 / 실적 발표 / 금리 발표 창은 동시에 뜨지 않음.
//   - 창을 띄우기 전에 popupGate 로 "팝업 자리"를 받아야 하고, 못 받으면 잠시 뒤 다시 시도함.
//   - 뉴스나 실적 창이 떠 있는 동안에는 뉴스/실적 타이머를 모두 멈춤(hold). 닫히면 이어서 흐름(release).
//   - 다른 쪽(금리 발표 창)이 떠 있는 동안에도 밖에서 hold/release 로 뉴스/실적 타이머를 멈출 수 있음.
public final class NewsService {
    private static final Logger LOG = Logger.getLogger(NewsService.class.getName());
    private static final long POPUP_RETRY_MILLIS = 1_000; // 팝업 자리를 못 받았을 때 다시 시도할 간격

    private final NewsConfig config;
    private final NewsMaker maker;             // 기사를 만드는 쪽
    private final NewsPresenter presenter;     // 뉴스를 화면에 보여주는 쪽
    private final EarningsMaker earnings;     // 실적 발표를 만드는 쪽 (NULL 이면 실적 발표 안 함)
    private final ItemManager items;           // 아이템. 보유한 아이템만 호재 확률/변동률에 영향을 줌
    private final List<PriceChangeListener> listeners = new CopyOnWriteArrayList<PriceChangeListener>(); // 수치를 받는 쪽들
    private final Random random = new Random();

    // 아래는 lock 으로 보호함. (시작/정지/일시정지/예약이 여러 스레드에서 불리므로)
    private final Object lock = new Object();
    private ScheduledExecutorService executor;
    private ScheduledFuture<?> pending;  // 예약된 다음 뉴스 (없으면 NULL)
    private long dueAtNanos;             // pending 이 실행될 시각
    private boolean paused = false;      // 일시정지 중인지 (게임 일시정지, 메뉴, 상점 등)
    private int holds = 0;               // 팝업 때문에 멈춘 횟수. 0 보다 크면 타이머가 멈춰 있음 (일시정지와 별개로 셈)
    // 팝업 자리 받기 / 돌려주기. 기본은 항상 받을 수 있음 (Main 에서 setPopupGate 로 바꿈)
    private volatile BooleanSupplier popupGate = () -> true;
    private volatile Runnable popupClosed = () -> { };
    private double earningsSpeed = 1.0;  // 게임 속도 (2배속/0.5배속 아이템). 실적 발표 간격이 이 배수만큼 빨라지거나 느려짐
    private NewsArticle preparedNews;    // 미리 만들어 둔 다음 뉴스 (챗지피티 아이템으로 미리 봤을 때). 다음에 뜰 때 그대로 씀
    private long remainingMillis = -1;   // 일시정지 때문에 멈춰 있는 다음 뉴스까지 남은 시간 (-1 이면 멈춘 예약 없음)

    // 실적 발표 타이머. 뉴스와는 따로 흐름. (뉴스창이 닫히는 것과 상관없이 일정 간격으로 계속 반복)
    private ScheduledFuture<?> earningsPending;  // 예약된 다음 실적 발표 (없으면 NULL)
    private long earningsDueAtNanos;             // earningsPending 이 실행될 시각
    private long earningsRemainingMillis = -1;   // 일시정지 때문에 멈춰 있는 실적 발표까지 남은 시간 (-1 이면 없음)

    // 실적 발표 없이 뉴스만 쓸 때
    public NewsService(NewsConfig config, NewsMaker maker, NewsPresenter presenter, ItemManager items) {
        this(config, maker, null, presenter, items);
    }

    public NewsService(NewsConfig config, NewsMaker maker, EarningsMaker earnings, NewsPresenter presenter, ItemManager items) {
        this.config = config;
        this.maker = maker;
        this.earnings = earnings;
        this.presenter = presenter;
        this.items = items != null ? items : new ItemManager(); // 아이템 안 쓰면 빈 목록으로 처리
    }

    // 팝업 자리 관리. tryOpen: 팝업을 띄워도 되면 true (자리 차지). onClosed: 팝업이 닫혀서 자리를 돌려줌.
    public void setPopupGate(BooleanSupplier tryOpen, Runnable onClosed) {
        this.popupGate = tryOpen != null ? tryOpen : () -> true;
        this.popupClosed = onClosed != null ? onClosed : () -> { };
    }

    // 현재 속도에서의 실적 발표 간격(ms) (lock 안에서)
    private long earningsInterval() {
        return (long) (config.getEarningsIntervalMillis() / earningsSpeed);
    }

    // 게임 속도 바꾸기. 실적 발표까지 남은 시간도 같은 비율로 바뀜. (뉴스 간격은 그대로)
    public void setEarningsSpeed(double speed) {
        synchronized (lock) {
            if (speed <= 0 || speed == earningsSpeed) return;
            double ratio = earningsSpeed / speed;
            earningsSpeed = speed;
            if (executor == null || earnings == null) return;
            if (earningsPending != null) {
                long remain = Math.max(0, (earningsDueAtNanos - System.nanoTime()) / 1_000_000L);
                earningsPending.cancel(false);
                earningsPending = null;
                armEarnings((long) (remain * ratio));
            } else if (earningsRemainingMillis >= 0) {
                earningsRemainingMillis = (long) (earningsRemainingMillis * ratio);
            }
        }
    }

    // 즉시 실적 발표 (메이플시럽 아이템). 다른 창이 떠 있거나 멈춰 있으면 그게 끝나자마자 발표됨
    public void triggerEarningsNow() {
        synchronized (lock) {
            if (executor == null || earnings == null) return;
            if (earningsPending != null) {
                earningsPending.cancel(false);
                earningsPending = null;
            }
            if (frozen()) earningsRemainingMillis = 0;
            else armEarnings(0);
        }
    }

    // 다음에 뜰 뉴스를 미리 만들어서 돌려줌 (챗지피티 아이템). 다음 뉴스는 이 기사 그대로 뜸
    public NewsArticle peekNextNews() {
        synchronized (lock) {
            if (preparedNews == null) preparedNews = makeNews();
            return preparedNews;
        }
    }

    // 다음 뉴스까지 남은 시간(ms). 뉴스 창이 떠 있거나 알 수 없으면 -1
    public long getNewsRemainingMillis() {
        synchronized (lock) {
            if (executor == null) return -1;
            if (frozen()) return remainingMillis >= 0 ? remainingMillis : -1;
            if (pending == null) return -1;
            return Math.max(0, (dueAtNanos - System.nanoTime()) / 1_000_000L);
        }
    }

    // 다음에 띄울 기사 꺼내기: 미리 만들어 둔 기사가 있으면 그것, 없으면 새로 만듦
    // 주의: "synchronized 밖에서 선언한 지역 변수를 안에서 대입하고 밖에서 쓰는" 형태로 바꾸지 말 것.
    //       Eclipse/VS Code 의 자바 컴파일러가 그 형태를 잘못 컴파일해서(VerifyError) 뉴스 시스템 전체가 안 뜨는 문제가 있었음.
    private NewsArticle takeNextNews() {
        synchronized (lock) {
            NewsArticle prepared = preparedNews;
            preparedNews = null;
            if (prepared != null) {
                return prepared;
            }
            return makeNews();
        }
    }

    // 뉴스 기사 하나 만들기 (lock 안에서)
    private NewsArticle makeNews() {
        // 호재 기사가 만들어질 확률. 보유한 아이템 효과가 여기에 반영됨.
        double probability = items.applyGoodProbability(config.getPositiveProbability());
        boolean positive = random.nextDouble() < probability;
        return maker.make(positive, random);
    }

    // 타이머가 멈춰 있어야 하는지 (lock 안에서만)
    private boolean frozen() {
        return paused || holds > 0;
    }

    // 수치 전송할 그래프 결정용
    public void addPriceChangeListener(PriceChangeListener listener) { listeners.add(listener); }
    public void removePriceChangeListener(PriceChangeListener listener) { listeners.remove(listener); }

    // 뉴스 시작
    public void start() {
        synchronized (lock) {
            if (executor != null) return; // 이미 뉴스가 실행중인 경우
            executor = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "news-scheduler");
                t.setDaemon(true); // 창 끄면 뉴스도 같이 꺼짐
                return t;
            });
            scheduleNext(config.getInitialDelayMillis()); // 첫 뉴스 예약. 그 뒤는 뉴스창이 닫힐 때마다 이어서 예약됨
            if (earnings != null) { // 첫 실적 발표 예약 (멈춘 상태로 시작하면 남은 시간만 기억)
                if (frozen()) earningsRemainingMillis = earningsInterval();
                else armEarnings(earningsInterval());
            }
        }
    }

    // 뉴스 정지용. 스케쥴에 있던 예정된것도 다 지움.
    public void stop() {
        synchronized (lock) {
            if (executor == null) return;
            executor.shutdownNow();
            executor = null;
            pending = null;
            earningsPending = null;
            paused = false;
            holds = 0;
            remainingMillis = -1;
            earningsRemainingMillis = -1;
        }
    }

    // 예약된 뉴스/실적 발표를 멈추고 남은 시간을 기억 (lock 안에서, 흐르던 상태 -> 멈춘 상태로 바뀔 때만)
    private void freezeTimers() {
        if (pending != null) {
            long remain = (dueAtNanos - System.nanoTime()) / 1_000_000L;
            remainingMillis = Math.max(0, remain);
            pending.cancel(false);
            pending = null;
        }
        if (earningsPending != null) { // 실적 발표까지 남은 시간도 멈춤
            earningsRemainingMillis = Math.max(0, (earningsDueAtNanos - System.nanoTime()) / 1_000_000L);
            earningsPending.cancel(false);
            earningsPending = null;
        }
    }

    // 멈췄던 남은 시간부터 다시 예약 (lock 안에서, 멈춘 상태 -> 흐르는 상태로 바뀔 때만)
    private void unfreezeTimers() {
        if (remainingMillis >= 0) {
            long delay = remainingMillis;
            remainingMillis = -1;
            arm(delay);
        }
        if (earningsRemainingMillis >= 0) {
            long delay = earningsRemainingMillis;
            earningsRemainingMillis = -1;
            armEarnings(delay);
        }
    }

    // 팝업 때문에 뉴스/실적 타이머 멈춤 (떠 있는 창의 자동 닫힘은 안 멈춤). release 와 짝으로 부를 것
    public void hold() {
        synchronized (lock) {
            boolean wasFrozen = frozen();
            holds++;
            if (executor != null && !wasFrozen) freezeTimers();
        }
    }

    // hold 해제. 다른 이유(일시정지, 다른 hold)로 멈춰 있지 않으면 이어서 흐름
    public void release() {
        synchronized (lock) {
            if (holds == 0) return;
            holds--;
            if (executor != null && !frozen()) unfreezeTimers();
        }
    }

    // 일시정지. 다음 뉴스까지 남은 시간을 기억해 두고 시간을 멈춤. 떠 있는 뉴스창의 자동 닫힘도 멈춤.
    public void pause() {
        synchronized (lock) {
            if (executor == null || paused) return; // 시작 전이거나 이미 일시정지 중
            boolean wasFrozen = frozen();
            paused = true;
            if (!wasFrozen) freezeTimers(); // 팝업 때문에 이미 멈춰 있었다면 그대로 둠
        }
        presenter.pause();
    }

    // 일시정지 해제. 멈췄던 남은 시간부터 이어서 흐름.
    public void resume() {
        synchronized (lock) {
            if (executor == null || !paused) return; // 일시정지 중이 아니면 아무 일도 안 함
            paused = false;
            if (!frozen()) unfreezeTimers(); // 팝업이 떠 있으면 닫힐 때까지 계속 멈춤
        }
        presenter.resume();
    }

    public boolean isRunning() {
        synchronized (lock) { return executor != null; }
    }

    // 실적 발표까지 남은 시간(ms). 화면에 카운트다운을 띄울 때 씀. 일시정지 중에는 멈춘 값이 나옴. 실적 발표를 안 쓰면 -1.
    public long getEarningsRemainingMillis() {
        synchronized (lock) {
            if (executor == null || earnings == null) return -1;
            if (frozen()) return Math.max(0, earningsRemainingMillis);
            if (earningsPending == null) return -1;
            return Math.max(0, (earningsDueAtNanos - System.nanoTime()) / 1_000_000L);
        }
    }

    // 실적 발표 시간을 처음(설정한 간격)으로 되돌림. 목표 금액을 달성해서 게임이 초기화될 때 부르면 됨.
    // 일시정지 중이면 간격만 다시 채워 두고 재개할 때부터 흐름.
    public void resetEarnings() {
        synchronized (lock) {
            if (executor == null || earnings == null) return;
            if (earningsPending != null) {
                earningsPending.cancel(false);
                earningsPending = null;
            }
            if (frozen()) {
                earningsRemainingMillis = earningsInterval();
            } else {
                armEarnings(earningsInterval());
            }
        }
    }

    // ---- 예약 관련 (lock 안에서 불림) ----

    // 실적 발표를 delayMillis 뒤로 예약 (lock 잡은 상태에서만 부를 것)
    private void armEarnings(long delayMillis) {
        earningsDueAtNanos = System.nanoTime() + delayMillis * 1_000_000L;
        try {
            earningsPending = executor.schedule(this::fireEarnings, delayMillis, TimeUnit.MILLISECONDS);
        } catch (RejectedExecutionException e) {
            earningsPending = null; // stop() 과 겹친 경우
        }
    }

    // 실적 발표 시간이 되면 불림. 발표하고 바로 다음 발표를 예약함. (창이 열려 있든 닫혔든 상관없이 일정 간격)
    private void fireEarnings() {
        synchronized (lock) {
            earningsPending = null;
            if (frozen()) { // 일시정지/팝업과 딱 겹친 경우: 풀리면 바로 이어서 발표
                earningsRemainingMillis = 0;
                return;
            }
        }
        // 다른 팝업(뉴스/금리)이 떠 있으면 잠시 뒤 다시 시도
        if (!popupGate.getAsBoolean()) {
            synchronized (lock) {
                if (executor == null) return;
                if (frozen()) earningsRemainingMillis = POPUP_RETRY_MILLIS;
                else armEarnings(POPUP_RETRY_MILLIS);
            }
            return;
        }
        synchronized (lock) {
            if (executor == null) { popupClosed.run(); return; } // 그 사이 정지됨
            armEarnings(earningsInterval()); // 다음 실적 발표 예약 (창이 떠 있는 동안은 아래 hold 로 멈춤)
        }
        Runnable onClosed = popupClosedOnce();
        try {
            NewsArticle article = earnings.make(random);
            try {
                presenter.present(article, config.getAutoCloseMillis(), onClosed);
            } catch (Throwable t) {
                LOG.log(Level.SEVERE, "실적 발표 표시 중 오류", t);
                onClosed.run();
            }
            deliverImpact(article, true);
        } catch (Throwable t) {
            LOG.log(Level.SEVERE, "실적 발표 중 오류", t);
            onClosed.run();
        }
    }

    // 뉴스/실적 창을 띄울 때: 뉴스/실적 타이머를 멈추고, 창이 닫히면 한 번만 풀어주고 팝업 자리를 돌려주는 Runnable 반환
    private Runnable popupClosedOnce() {
        hold();
        AtomicBoolean done = new AtomicBoolean(false);
        return () -> {
            if (done.compareAndSet(false, true)) {
                release();
                popupClosed.run();
            }
        };
    }

    // 다음 뉴스를 delayMillis 뒤로 예약. 일시정지 중이면 시간은 안 흐르고, 재개할 때부터 흐름.
    private void scheduleNext(long delayMillis) {
        synchronized (lock) {
            if (executor == null) return; // 이미 정지됨
            if (frozen()) {
                remainingMillis = delayMillis;
                return;
            }
            arm(delayMillis);
        }
    }

    // 실제로 예약 걸기 (lock 잡은 상태에서만 부를 것)
    private void arm(long delayMillis) {
        dueAtNanos = System.nanoTime() + delayMillis * 1_000_000L;
        try {
            pending = executor.schedule(this::fire, delayMillis, TimeUnit.MILLISECONDS);
        } catch (RejectedExecutionException e) {
            pending = null; // stop() 과 겹친 경우
        }
    }

    // 예약한 시간이 되면 불림
    private void fire() {
        synchronized (lock) {
            pending = null;
            if (frozen()) { // 일시정지/팝업과 딱 겹친 경우: 풀리면 바로 이어서 띄움
                remainingMillis = 0;
                return;
            }
        }
        // 다른 팝업(실적/금리)이 떠 있으면 잠시 뒤 다시 시도
        if (!popupGate.getAsBoolean()) {
            scheduleNext(POPUP_RETRY_MILLIS);
            return;
        }
        publishNext();
    }

    // ---- 여기서부터 스케쥴 스레드에서 실행 ----

    // 다음 뉴스를 만들어서 띄움. 창이 닫히면 다음 뉴스를 예약함.
    private void publishNext() {
        try {
            // 미리 만들어 둔 기사(챗지피티로 미리 본 것)가 있으면 그대로 띄움
            show(takeNextNews());
        } catch (Throwable t) {
            // 예외 처리. 오류가 나도 뉴스는 계속 진행함. (기사를 못 만들었으면 받아 둔 팝업 자리도 돌려줌)
            LOG.log(Level.SEVERE, "뉴스 발행 중 오류", t);
            popupClosed.run();
            scheduleNext(config.getIntervalMillis());
        }
    }

    // 뉴스를 화면에 띄우고, 수치가 있으면 받는 쪽들에게 전달함. 창이 닫히면 다음 뉴스를 예약함. (닫혔다는 알림은 한 번만 처리)
    private void show(NewsArticle article) {
        Runnable releasePopup = popupClosedOnce(); // 창이 떠 있는 동안 실적 타이머도 멈춤
        AtomicBoolean closed = new AtomicBoolean(false);
        Runnable onClosed = () -> {
            if (closed.compareAndSet(false, true)) {
                releasePopup.run();
                scheduleNext(config.getIntervalMillis());
            }
        };
        try {
            presenter.present(article, config.getAutoCloseMillis(), onClosed);
        } catch (Throwable t) {
            LOG.log(Level.SEVERE, "뉴스 표시 중 오류: " + article, t);
            onClosed.run(); // 표시에 실패해도 뉴스 진행은 멈추지 않게 함
        }
        deliverImpact(article, false);
    }

    // 수치가 있는 뉴스면 아이템 효과를 반영해서 받는 쪽들에게 전달
    private void deliverImpact(NewsArticle article, boolean isEarnings) {
        if (!article.hasImpact()) return;
        try {
            PriceChange change = new PriceChange(article.getTitle(), applyItems(article.getImpact()), System.currentTimeMillis(), isEarnings);
            for (PriceChangeListener l : listeners) {
                try {
                    l.onPriceChange(change);
                } catch (Throwable t) { // 만약 일부만 오류가 발생하면 정상 출력 후 오류만 따로 처리함
                    LOG.log(Level.SEVERE, "수치 전달 중 오류: " + change, t);
                }
            }
        } catch (Throwable t) {
            LOG.log(Level.SEVERE, "수치 계산 중 오류: " + article, t);
        }
    }

    // 보유한 아이템 효과를 반영한 변동률로 바꿈. 보유한 게 없으면 값이 그대로임.
    private StockImpact applyItems(StockImpact impact) {
        Map<String, Double> adjusted = new LinkedHashMap<String, Double>();
        for (Map.Entry<String, Double> e : impact.getChangePercents().entrySet()) {
            adjusted.put(e.getKey(), items.applyChangePercent(e.getKey(), e.getValue()));
        }
        return new StockImpact(adjusted);
    }
}
