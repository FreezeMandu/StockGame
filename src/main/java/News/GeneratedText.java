package News;

import java.util.Map;

// 생성기가 만든 기사 글 (제목 + 본문).
// intended 는 생성기가 "이 종목은 호재(+1)/악재(-1)로 쓴 글"이라고 의도한 방향인데, 분석기에는 넘기지 않음.
// 분석이 글을 제대로 읽는지 확인하는 테스트용이고, 실제 게임 동작에는 쓰이지 않음.
public final class GeneratedText {
    private final String title;
    private final String body;
    private final Map<String, Integer> intended;

    public GeneratedText(String title, String body, Map<String, Integer> intended) {
        this.title = title;
        this.body = body;
        this.intended = Map.copyOf(intended);
    }

    public String getTitle() { return title; }
    public String getBody() { return body; }
    public Map<String, Integer> getIntended() { return intended; }
}
