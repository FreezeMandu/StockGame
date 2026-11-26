package Event.src.stockgame.news;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * 뉴스 파일 읽음
 *
 * news/이벤트이름/ 형태이며 파일 하나당 한 묶음임.
 *   news.txt, news.jpg   첫 뉴스
 *   good.txt, good.jpg   호재 후속 뉴스
 *   bad.txt,  bad.jpg    악재 후속 뉴스 
 *   meta.properties      변동률. 직접 설정 가능
 *
 * txt 첫줄이 제목. 그 뒤로는 내용.
 */
public final class NewsRepository {
    private static final String[] IMAGE_EXTENSIONS = {".jpg", ".jpeg", ".png"};

    private NewsRepository() {}

    public static List<NewsEvent> load(Path root) throws IOException {
        if (!Files.isDirectory(root)) {
            throw new IOException("뉴스 폴더를 찾을 수 없습니다: " + root.toAbsolutePath());
        }
        // 폴더 내부 확인
        List<Path> dirs = new ArrayList<Path>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(root)) {
            for (Path p : stream) {
                if (Files.isDirectory(p)) dirs.add(p);
            }
        }
        Collections.sort(dirs);

        List<NewsEvent> events = new ArrayList<NewsEvent>();
        for (Path dir : dirs) {
            events.add(loadEvent(dir));
        }
        if (events.isEmpty()) {
            throw new IOException("뉴스 폴더가 비어 있습니다: " + root.toAbsolutePath());
        }
        return events;
    }

    // 폴더 하나를 뉴스 한 묶음으로 읽기
    private static NewsEvent loadEvent(Path dir) throws IOException {
        String id = dir.getFileName().toString();
        Properties meta = loadProperties(dir, id);

        // good.txt / bad.txt 유무로 단발성인지 확인함
        boolean hasGood = findFile(dir, "good", ".txt") != null;
        boolean hasBad = findFile(dir, "bad", ".txt") != null;
        if (hasGood != hasBad) {
            throw new IOException(id + ": good.txt 와 bad.txt 는 둘 다 있거나 둘 다 없어야 합니다.");
        }

        // 단발성이면 바로 수치 전송
        if (!hasGood) {
            StockImpact impact = readImpact(id, meta, "");
            NewsArticle only = readArticle(id, dir, "news", NewsKind.STANDALONE, impact);
            return new NewsEvent(id, only, null, null, 0.5);
        }

        // 후속이 있는 형태. 첫 뉴스는 수치 전달 안함. 후속 뉴스 나온 후 수치 전송
        NewsArticle opening = readArticle(id, dir, "news", NewsKind.INITIAL, null);
        NewsArticle good = readArticle(id, dir, "good", NewsKind.FOLLOW_UP_GOOD, readImpact(id, meta, "good."));
        NewsArticle bad = readArticle(id, dir, "bad", NewsKind.FOLLOW_UP_BAD, readImpact(id, meta, "bad."));

        // 호재 확률. 직접 설정 가능. 현재 0.5
        double goodProbability = 0.5;
        String p = meta.getProperty("goodProbability");
        if (p != null) {
            try {
                goodProbability = Double.parseDouble(p.trim());
            } catch (NumberFormatException e) {
                throw new IOException(id + ": goodProbability 가 숫자가 아닙니다: " + p);
            }
            if (goodProbability < 0 || goodProbability > 1) {
                throw new IOException(id + ": goodProbability 는 0~1 사이여야 합니다: " + p);
            }
        }
        return new NewsEvent(id, opening, good, bad, goodProbability);
    }

    private static Properties loadProperties(Path dir, String id) throws IOException {
        Path file = findFile(dir, "meta", ".properties");
        if (file == null) {
            throw new IOException(id + ": meta.properties 가 없습니다.");
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(file);
             Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            props.load(reader);
        }
        return props;
    }

    // "impact.종목코드=변동률" 줄들을 모아 종목별 변동률로 만듬. prefix 는 "" / "good." / "bad."
    private static StockImpact readImpact(String id, Properties meta, String prefix) throws IOException {
        String keyPrefix = prefix + "impact.";
        Map<String, Double> changes = new LinkedHashMap<String, Double>();

        List<String> keys = new ArrayList<String>(meta.stringPropertyNames());
        Collections.sort(keys); // 항상 오름차순으로 읽게 설정.
        for (String key : keys) {
            if (!key.startsWith(keyPrefix)) continue;

            // 키에서 종목 코드 꺼내기
            String stock = key.substring(keyPrefix.length()).trim();
            if (stock.isEmpty()) {
                throw new IOException(id + ": '" + key + "' 에 종목 코드가 없습니다.");
            }
            // 값에서 변동률 꺼내기
            String raw = meta.getProperty(key).trim();
            try {
                changes.put(stock, Double.valueOf(Double.parseDouble(raw)));
            } catch (NumberFormatException e) {
                throw new IOException(id + ": '" + key + "' 가 숫자가 아닙니다: " + raw);
            }
        }
        if (changes.isEmpty()) {
            throw new IOException(id + ": meta.properties 에 '" + keyPrefix + "종목코드=변동률' 형식의 줄이 필요합니다. 예) "
                    + keyPrefix + "AAA=+5.0");
        }
        return new StockImpact(changes);
    }

    // base.txt로 같은 이미지를 묶음.
    private static NewsArticle readArticle(String id, Path dir, String base, NewsKind kind, StockImpact impact)
            throws IOException {
        Path txt = findFile(dir, base, ".txt");
        if (txt == null) {
            throw new IOException(id + ": " + base + ".txt 가 없습니다.");
        }
        String text = new String(Files.readAllBytes(txt), StandardCharsets.UTF_8);
        if (text.startsWith("\uFEFF")) text = text.substring(1); // 메모장이 붙이는 BOM 제거

        // 첫 번째 비어 있지 않은 줄 = 제목
        String[] lines = text.split("\r?\n", -1);
        int i = 0;
        while (i < lines.length && lines[i].trim().isEmpty()) i++;
        if (i >= lines.length) {
            throw new IOException(id + ": " + txt.getFileName() + " 가 비어 있습니다.");
        }
        String title = lines[i].trim();

        // 나머지 줄 = 본문
        StringBuilder body = new StringBuilder();
        for (int j = i + 1; j < lines.length; j++) {
            body.append(lines[j]).append('\n');
        }

        // 같은 이름의 이미지 찾기 (없으면 null)
        Path image = null;
        for (String ext : IMAGE_EXTENSIONS) {
            image = findFile(dir, base, ext);
            if (image != null) break;
        }
        return new NewsArticle(id, kind, title, body.toString().trim(), image, impact);
    }

    // 대소문자 구분 없이 파일 찾기 (없으면 null)
    private static Path findFile(Path dir, String base, String ext) throws IOException {
        String wanted = base + ext;
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
            for (Path p : stream) {
                if (Files.isRegularFile(p) && p.getFileName().toString().equalsIgnoreCase(wanted)) {
                    return p;
                }
            }
        }
        return null;
    }
}