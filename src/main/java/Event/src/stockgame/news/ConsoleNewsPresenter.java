package Event.src.stockgame.news;

//UI없이 뉴스 띄우기. 나중에 완성되면 삭제할것.
public final class ConsoleNewsPresenter implements NewsPresenter {
    @Override
    public void present(NewsArticle a) {
        System.out.println("=== [" + a.getKind() + "] " + a.getTitle() + " ===");
        if (!a.getBody().isEmpty()) System.out.println(a.getBody());
        System.out.println("(이미지: " + (a.getImagePath() == null ? "없음" : a.getImagePath().getFileName()) + ")");
        System.out.println();
    }
}
