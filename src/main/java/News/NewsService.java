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
import java.util.logging.Level;
import java.util.logging.Logger;

import Item.ItemManager;

// 뉴스 진행용 클래스
// 흐름: 기사 자동 생성/분석 -> 뉴스창 띄움 + 수치 전달 -> 창이 닫힘(닫기 버튼 또는 자동 닫힘) -> 일정 시간 뒤 다음 뉴스 -> ...
// 일시정지(pause)하면 다음 뉴스까지 남은 시간이 멈추고, 재개(resume)하면 남은 시간부터 이어서 흐름.
public final class NewsService {
    private static final Logger LOG = Logger.getLogger(NewsService.class.getName());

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
    private boolean paused = false;      // 일시정지 중인지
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
            if (earnings != null) armEarnings(config.getEarningsIntervalMillis()); // 첫 실적 발표 예약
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
            remainingMillis = -1;
            earningsRemainingMillis = -1;
        }
    }

    // 일시정지. 다음 뉴스까지 남은 시간을 기억해 두고 시간을 멈춤. 떠 있는 뉴스창의 자동 닫힘도 멈춤.
    public void pause() {
        synchronized (lock) {
            if (executor == null || paused) return; // 시작 전이거나 이미 일시정지 중
            paused = true;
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
        presenter.pause();
    }

    // 일시정지 해제. 멈췄던 남은 시간부터 이어서 흐름.
    public void resume() {
        synchronized (lock) {
            if (executor == null || !paused) return; // 일시정지 중이 아니면 아무 일도 안 함
            paused = false;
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
        presenter.resume();
    }

    public boolean isRunning() {
        synchronized (lock) { return executor != null; }
    }

    // 실적 발표까지 남은 시간(ms). 화면에 카운트다운을 띄울 때 씀. 일시정지 중에는 멈춘 값이 나옴. 실적 발표를 안 쓰면 -1.
    public long getEarningsRemainingMillis() {
        synchronized (lock) {
            if (executor == null || earnings == null) return -1;
            if (paused) return Math.max(0, earningsRemainingMillis);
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
            if (paused) {
                earningsRemainingMillis = config.getEarningsIntervalMillis();
            } else {
                armEarnings(config.getEarningsIntervalMillis());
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
            if (paused) { // 일시정지와 딱 겹친 경우: 재개하면 바로 이어서 발표
                earningsRemainingMillis = 0;
                return;
            }
            armEarnings(config.getEarningsIntervalMillis());
        }
        try {
            NewsArticle article = earnings.make(random);
            try {
                presenter.present(article, config.getAutoCloseMillis(), () -> { }); // 닫혀도 뉴스 타이머엔 영향 없음
            } catch (Throwable t) {
                LOG.log(Level.SEVERE, "실적 발표 표시 중 오류", t);
            }
            deliverImpact(article, true);
        } catch (Throwable t) {
            LOG.log(Level.SEVERE, "실적 발표 중 오류", t);
        }
    }

    // 다음 뉴스를 delayMillis 뒤로 예약. 일시정지 중이면 시간은 안 흐르고, 재개할 때부터 흐름.
    private void scheduleNext(long delayMillis) {
        synchronized (lock) {
            if (executor == null) return; // 이미 정지됨
            if (paused) {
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
            if (paused) { // 일시정지와 딱 겹친 경우: 재개하면 바로 이어서 띄움
                remainingMillis = 0;
                return;
            }
        }
        publishNext();
    }

    // ---- 여기서부터 스케쥴 스레드에서 실행 ----

    // 다음 뉴스를 만들어서 띄움. 창이 닫히면 다음 뉴스를 예약함.
    private void publishNext() {
        try {
            // 호재 기사가 만들어질 확률. 보유한 아이템 효과가 여기에 반영됨.
            double probability = items.applyGoodProbability(config.getPositiveProbability());
            boolean positive = random.nextDouble() < probability;
            show(maker.make(positive, random));
        } catch (Throwable t) {
            // 예외 처리. 오류가 나도 뉴스는 계속 진행함.
            LOG.log(Level.SEVERE, "뉴스 발행 중 오류", t);
            scheduleNext(config.getIntervalMillis());
        }
    }

    // 뉴스를 화면에 띄우고, 수치가 있으면 받는 쪽들에게 전달함. 창이 닫히면 다음 뉴스를 예약함. (닫혔다는 알림은 한 번만 처리)
    private void show(NewsArticle article) {
        AtomicBoolean closed = new AtomicBoolean(false);
        Runnable onClosed = () -> {
            if (closed.compareAndSet(false, true)) scheduleNext(config.getIntervalMillis());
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
