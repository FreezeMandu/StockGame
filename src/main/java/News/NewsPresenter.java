package News;

// 뉴스 화면에 보여줌. 팝업 방식 바꾸려면 이거 건드리면 됨.
public interface NewsPresenter {
    // autoCloseMillis 동안 안 닫으면 뉴스창을 자동으로 닫아야 함.
    // 뉴스창이 닫히면(닫기 버튼, 자동 닫힘, 창의 X 버튼 전부) onClosed.run() 을 꼭 불러야 함. 안 부르면 다음 뉴스가 안 뜸.
    void present(NewsArticle article, long autoCloseMillis, Runnable onClosed);

    // 게임이 일시정지되면 불림. 떠 있는 뉴스창의 자동 닫힘 시간도 같이 멈춰야 함.
    default void pause() {}

    // 일시정지가 풀리면 불림. 멈춘 시간부터 이어서 흘러야 함.
    default void resume() {}
}
