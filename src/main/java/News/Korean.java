package News;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// 한국어 조사(은/는, 이/가, 을/를, 과/와, 로/으로)를 앞 글자 받침에 맞게 붙여주는 도구
final class Korean {
    private static final Pattern TOKEN = Pattern.compile("\\{([A-Z])(?::(은|이|을|과|로))?\\}");

    private Korean() {}

    // 마지막 글자에 받침이 있는지. 한글이 아니면(영어 등) 받침 없는 것으로 처리함.
    static boolean hasFinal(String word) {
        char c = word.charAt(word.length() - 1);
        return c >= 0xAC00 && c <= 0xD7A3 && (c - 0xAC00) % 28 != 0;
    }

    // 받침이 ㄹ 인지 ('로' 는 ㄹ 받침일 때 '으로' 가 아니라 '로')
    private static boolean endsWithRieul(String word) {
        char c = word.charAt(word.length() - 1);
        return c >= 0xAC00 && c <= 0xD7A3 && (c - 0xAC00) % 28 == 8;
    }

    // 조사 하나 고르기
    static String josa(String word, String type) {
        boolean fin = hasFinal(word);
        switch (type) {
            case "은": return fin ? "은" : "는";
            case "이": return fin ? "이" : "가";
            case "을": return fin ? "을" : "를";
            case "과": return fin ? "과" : "와";
            case "로": return (fin && !endsWithRieul(word)) ? "으로" : "로";
            default: return "";
        }
    }

    // 문장 틀의 {A} {A:은} {B:이} 같은 부분을 이름으로 바꿈.  예) "{A:은} 호조" -> "칠성 전자는 호조"
    static String fill(String template, Map<String, String> names) {
        Matcher m = TOKEN.matcher(template);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String name = names.get(m.group(1));
            if (name == null) throw new IllegalArgumentException("문장 틀에 쓴 {" + m.group(1) + "} 에 해당하는 이름이 없습니다: " + template);
            String type = m.group(2);
            m.appendReplacement(sb, Matcher.quoteReplacement(type == null ? name : name + josa(name, type)));
        }
        m.appendTail(sb);
        return sb.toString();
    }
}
