package News;

// 기사 글을 만드는 쪽. positive 가 true 면 호재 기사, false 면 악재 기사를 만듦.
// 지금은 문장 틀 방식(TemplateArticleGenerator)이고, 나중에 다른 방식으로 바꾸고 싶으면 이걸 새로 구현하면 됨.
public interface ArticleGenerator {
    GeneratedText generate(boolean positive);
}
