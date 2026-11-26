package Event.src.stockgame.news;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

// 뉴스 진행용 클래스
public final class NewsService {
    private static final Logger LOG = Logger.getLogger(NewsService.class.getName());

    private final NewsConfig config;
    private final List<NewsEvent> events;      // 전체 뉴스
    private final NewsPresenter presenter;     // 뉴스를 화면에 보여주는 쪽
    private final List<PriceChangeListener> listeners = new CopyOnWriteArrayList<PriceChangeListener>(); // 수치를 받는 쪽들
    private final Random random = new Random();

    // 스케쥴 스레드에서만 사용함. 아래 3줄
    private final Deque<NewsEvent> queue = new ArrayDeque<NewsEvent>(); // 앞으로 보여줄 뉴스 순서
    private NewsEvent lastEvent;    // 방금 보여준 뉴스
    private boolean filledOnce;     // 뉴스 중복 여부 확인함. 

    private ScheduledExecutorService executor;

    public NewsService(NewsConfig config, List<NewsEvent> events, NewsPresenter presenter) {
        if (events == null || events.isEmpty()) {
            throw new IllegalArgumentException("뉴스가 하나도 없습니다.");
        }
        this.config = config;
        this.events = new ArrayList<NewsEvent>(events);
        this.presenter = presenter;
    }

    // 수치 전송할 그래프 결정용
    public void addPriceChangeListener(PriceChangeListener listener) { listeners.add(listener); }
    public void removePriceChangeListener(PriceChangeListener listener) { listeners.remove(listener); }

    // 뉴스 시작
    public synchronized void start() {
        if (executor != null) return; // 이미 뉴스가 실행중인 경우
        executor = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
            @Override
            public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "news-scheduler");
                t.setDaemon(true); // 창 끄면 뉴스도 같이 꺼짐
                return t;
            }
        });
        // 일정 간격마다 다음 뉴스를 띄움
        executor.scheduleAtFixedRate(new Runnable() {
            @Override
            public void run() { publishNext(); }
        }, config.getInitialDelayMillis(), config.getIntervalMillis(), TimeUnit.MILLISECONDS);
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

    // 여기서 부터 스케쥴 스레들러 용

    // 다음 뉴스를 띄움. 이미 후속 뉴스가 있으면 그 뒤로 미룸.
    private void publishNext() {
        try {
            final NewsEvent event = nextEvent();
            if (event == null) { // 반복 안하게 하는 용도.
                executor.shutdown(); // 새 뉴스 지우기. 
                return;
            }
            publish(event.getOpening());

            if (event.hasFollowUp()) {
                final NewsArticle followUp = event.pickFollowUp(random); // 호재/악재 결정
                executor.schedule(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            publish(followUp);
                        } catch (Throwable t) {
                            LOG.log(Level.SEVERE, "후속 뉴스 처리 중 오류: " + followUp, t);
                        }
                    }
                }, config.getFollowUpDelayMillis(), TimeUnit.MILLISECONDS);
            }
        } catch (Throwable t) {
            // 예외 처리.
            LOG.log(Level.SEVERE, "뉴스 발행 중 오류", t);
        }
    }

    // 뉴스를 화면에 띄우고, 수치가 있으면 받는 쪽들에게 전달함
    private void publish(NewsArticle article) {
        try {
            presenter.present(article);
        } catch (Throwable t) {
            LOG.log(Level.SEVERE, "뉴스 표시 중 오류: " + article, t);
        }
        if (article.hasImpact()) {
            PriceChange change = new PriceChange(article, System.currentTimeMillis());
            for (PriceChangeListener l : listeners) {
                try {
                    l.onPriceChange(change);
                } catch (Throwable t) { // 만약 일부만 오류가 발생하면 정상 출력 후 오류만 따로 처리함
                    LOG.log(Level.SEVERE, "수치 전달 중 오류: " + change, t);
                }
            }
        }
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
