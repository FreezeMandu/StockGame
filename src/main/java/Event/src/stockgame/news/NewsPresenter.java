package Event.src.stockgame.news;

// 뉴스 화면에 보여줌. 팝업 방식 바꾸려면 이거 건드리면 됨.
public interface NewsPresenter {
    void present(NewsArticle article);
}
