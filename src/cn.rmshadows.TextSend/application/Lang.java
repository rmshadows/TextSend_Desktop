package application;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 界面文案。改中文改 resources/lang/zh.properties，改英文改 en.properties。
 * 代码里写 Lang.t("键")。缺英文仍显示中文。
 */
public final class Lang {
    private static final Map<String, String> ZH = load("zh");
    private static final Map<String, String> EN = load("en");

    private Lang() {
    }

    public static String t(String key) {
        if (key == null) {
            return "";
        }
        String zh = ZH.get(key);
        if (UserConfig.isEnglish()) {
            String en = EN.get(key);
            if (en != null && !en.isEmpty()) {
                return en;
            }
        }
        return zh != null ? zh : key;
    }

    private static Map<String, String> load(String name) {
        Map<String, String> map = new LinkedHashMap<>();
        String path = "/lang/" + name + ".properties";
        InputStream in = Lang.class.getResourceAsStream(path);
        if (in == null) {
            in = Lang.class.getResourceAsStream("/resources/lang/" + name + ".properties");
        }
        if (in == null) {
            System.err.println("TextSend: 缺少语言文件 " + path);
            return map;
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty() || line.charAt(0) == '#') {
                    continue;
                }
                int eq = line.indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                String key = line.substring(0, eq);
                String value = line.substring(eq + 1);
                if ("<<".equals(value)) {
                    StringBuilder block = new StringBuilder();
                    while ((line = reader.readLine()) != null && !">>".equals(line)) {
                        if (block.length() > 0) {
                            block.append('\n');
                        }
                        block.append(line);
                    }
                    map.put(key, block.toString());
                } else {
                    map.put(key, unescape(value));
                }
            }
        } catch (Exception e) {
            System.err.println("TextSend: 读不到语言文件 " + path + "：" + e.getMessage());
        }
        return map;
    }

    /** 只处理反斜杠、换行、回车、制表符，以及 u 加四位十六进制。值的前后空格保留。 */
    private static String unescape(String raw) {
        StringBuilder out = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c != '\\' || i + 1 >= raw.length()) {
                out.append(c);
                continue;
            }
            char n = raw.charAt(++i);
            switch (n) {
                case 'n' -> out.append('\n');
                case 'r' -> out.append('\r');
                case 't' -> out.append('\t');
                case '\\' -> out.append('\\');
                case 'u' -> {
                    if (i + 4 < raw.length()) {
                        out.append((char) Integer.parseInt(raw.substring(i + 1, i + 5), 16));
                        i += 4;
                    }
                }
                default -> out.append(n);
            }
        }
        return out.toString();
    }
}
