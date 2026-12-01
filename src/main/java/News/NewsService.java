package News;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

import Item.ItemManager;

// 뉴스 진행용 클래스
// 흐름: 뉴스 뜸 -> 창이 닫힘(닫기 버튼 또는 자동 닫힘) -> 일정 시간 뒤 다음 뉴스(또는 후속 뉴스) -> ... 이 순서대로 하나씩 이어짐.
public final class NewsService {
    private static final Logger LOG = Logger.getLogger(NewsService.class.getName());

    private final NewsConfig config;
    private final List<NewsEvent> events;      // 전체 뉴스
    private final NewsPresenter presenter;     // 뉴스를 화면에 보여주는 쪽
    private final ItemManager items;           // 아이템. 보유한 아이템만 호재 확률/변동률에 영향을 줌.
    private final List<PriceChangeListener> listeners = new CopyOnWriteArrayList<PriceChangeListener>(); // 수치를 받는 쪽들
    private final Random random = new Random();

    // 스케쥴 스레드에서만 사용함. 아래 3줄
    private final Deque<NewsEvent> queue = new ArrayDeque<NewsEvent>(); // 앞으로 보여줄 뉴스 순서
    private NewsEvent lastEvent;    // 방금 보여준 뉴스
    private boolean filledOnce;     // 뉴스 중복 여부 확인함. 

    private volatile ScheduledExecutorService executor;

    public NewsService(NewsConfig config, List<NewsEvent> events, NewsPresenter presenter, ItemManager items) {
        if (events == null || events.isEmpty()) {
            throw new IllegalArgumentException("뉴스가 하나도 없습니다.");
        }
        this.config = config;
        this.events = new ArrayList<NewsEvent>(events);
        this.presenter = presenter;
        this.items = items != null ? items : new ItemManager(); // 아이템 안 쓰면 빈 목록으로 처리
    }

    // 수치 전송할 그래프 결정용
    public void addPriceChangeListener(PriceChangeListener listener) { listeners.add(listener); }
    public void removePriceChangeListener(PriceChangeListener listener) { listeners.remove(listener); }

    // 뉴스 시작
    public synchronized void start() {
        if (executor != null) return; // 이미 뉴스가 실행중인 경우
        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "news-scheduler");
            t.setDaemon(true); // 창 끄면 뉴스도 같이 꺼짐
            return t;
        });
        schedule(this::publishNext, config.getInitialDelayMillis()); // 첫 뉴스 예약. 그 뒤는 뉴스창이 닫힐 때마다 이어서 예약됨
    }
 // 뉴스 정지용. 스케쥴에 있던 예정된것도 다 지움.
    public synchronized void stop() {
        if (executor == null) return;
        executor.shutdownNow();
        executor = null;
    }

    public synchronized boolean isRunning() {
        return executor != null && !executor.isShutdown();
    }

    // 일정 시간 뒤에 작업 하나 예약함. 이미 정지된 경우엔 조용히 무시함.
    private void schedule(Runnable task, long delayMillis) {
        ScheduledExecutorService ex = executor;
        if (ex == null) return;
        try {
            ex.schedule(task, delayMillis, TimeUnit.MILLISECONDS);
        } catch (RejectedExecutionException e) {
            // stop() 이 먼저 불린 경우
        }
    }

    // 여기서 부터 스케쥴 스레들러 용

    // 다음 뉴스를 띄움. 첫 뉴스창이 닫히면 후속 뉴스(있으면) 또는 다음 뉴스를 예약함.
    private void publishNext() {
        try {
            NewsEvent event = nextEvent();
            if (event == null) { // 반복 안하게 하는 용도.
                executor.shutdown(); // 더 보여줄 뉴스 없음. 
                return;
            }
            Runnable afterClosed = event.hasFollowUp()
                    ? () -> schedule(() -> publishFollowUp(event), config.getFollowUpDelayMillis())
                    : () -> schedule(this::publishNext, config.getIntervalMillis());
            show(event.getOpening(), afterClosed);
        } catch (Throwable t) {
            // 예외 처리. 오류가 나도 뉴스는 계속 진행함.
            LOG.log(Level.SEVERE, "뉴스 발행 중 오류", t);
            schedule(this::publishNext, config.getIntervalMillis());
        }
    }

    // 후속 뉴스 띄움. 호재/악재는 이 순간에 보유한 아이템 기준으로 결정함. (첫 뉴스 보고 아이템을 산 경우도 반영됨)
    private void publishFollowUp(NewsEvent event) {
        try {
            double probability = items.applyGoodProbability(event.getGoodProbability());
            NewsArticle followUp = event.pickFollowUp(random, probability); // 호재/악재 결정
            show(followUp, () -> schedule(this::publishNext, config.getIntervalMillis()));
        } catch (Throwable t) {
            LOG.log(Level.SEVERE, "후속 뉴스 처리 중 오류: " + event.getId(), t);
            schedule(this::publishNext, config.getIntervalMillis());
        }
    }

    // 뉴스를 화면에 띄우고, 수치가 있으면 받는 쪽들에게 전달함. 창이 닫히면 afterClosed 를 딱 한 번만 실행함.
    private void show(NewsArticle article, Runnable afterClosed) {
        AtomicBoolean closed = new AtomicBoolean(false);
        Runnable onClosed = () -> {
            if (closed.compareAndSet(false, true)) afterClosed.run(); // 두 번 불려도 한 번만
        };
        try {
            presenter.present(article, config.getAutoCloseMillis(), onClosed);
        } catch (Throwable t) {
            LOG.log(Level.SEVERE, "뉴스 표시 중 오류: " + article, t);
            onClosed.run(); // 표시에 실패해도 뉴스 진행은 멈추지 않게 함
        }
        deliverImpact(article);
    }

    // 수치가 있는 뉴스면 아이템 효과를 반영해서 받는 쪽들에게 전달
    private void deliverImpact(NewsArticle article) {
        if (!article.hasImpact()) return;
        try {
            PriceChange change = new PriceChange(article, applyItems(article.getImpact()), System.currentTimeMillis());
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

    // 다음 뉴스 꺼내기. 없으면 NULL로 처리함
    private NewsEvent nextEvent() {
        if (queue.isEmpty()) {
            if (filledOnce && !config.isLoop()) return null; // 더 없어서 반복 안되면 끝남.
            refill();
            filledOnce = true;
        }
        lastEvent = queue.poll();
        return lastEvent;
    }

    // 전체 뉴스를 섞어서 다시 채우기. 모두 랜덤으로 섞임
    private void refill() {
        List<NewsEvent> shuffled = new ArrayList<NewsEvent>(events);
        Collections.shuffle(shuffled, random);
        // 같은 뉴스 두번 연속으로 나오지 않도록 방지하는 용도. 전 뉴스와 섞은 후 첫 뉴스가 같으면 다시 섞음.
        if (lastEvent != null && shuffled.size() > 1 && shuffled.get(0) == lastEvent) {
            Collections.swap(shuffled, 0, shuffled.size() - 1);
        }
        queue.addAll(shuffled);
    }
}
