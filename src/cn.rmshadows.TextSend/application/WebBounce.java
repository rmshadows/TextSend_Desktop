package application;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * 可选：把局域网兼容页链接包进自建 HTTPS 跳转地址，
 * 让 iOS 相机扫到 https:// 而不必手输 http://。
 * 默认关；跳转页模板见仓库 web-bounce/。
 */
public final class WebBounce {
    private WebBounce() {
    }

    /**
     * 配置开着且基址合法时返回跳转 URL，否则返回局域网原链接。
     * 开着但基址坏了时返回 null（界面提示去设置）。
     */
    public static String forQr(String lanPageUrl) {
        if (lanPageUrl == null || lanPageUrl.isBlank()) {
            return lanPageUrl;
        }
        if (!UserConfig.isWebBounceEnabled()) {
            return lanPageUrl;
        }
        String base = expandBase(UserConfig.getWebBounceBase());
        if (base == null || base.isEmpty()) {
            return null;
        }
        return wrap(base, lanPageUrl);
    }

    /**
     * 补全跳转基址。空串返回 ""；写不出来返回 null。
     * 没写协议默认 https，写了 http:// 才用 http。没写路径默认 /r.html，写了路径就保持。
     */
    public static String expandBase(String raw) {
        if (raw == null) {
            return "";
        }
        String s = raw.trim();
        while (s.endsWith("?") || s.endsWith("&") || s.endsWith("#")) {
            s = s.substring(0, s.length() - 1).trim();
        }
        if (s.isEmpty()) {
            return "";
        }
        if (s.indexOf('?') >= 0 || s.indexOf('#') >= 0) {
            return null;
        }
        String withScheme = s;
        if (!hasHttpScheme(s)) {
            withScheme = "https://" + s;
        }
        URI uri;
        try {
            uri = URI.create(withScheme);
        } catch (Exception e) {
            return null;
        }
        String scheme = uri.getScheme();
        if (scheme == null) {
            return null;
        }
        if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
            return null;
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            return null;
        }
        String path = uri.getRawPath();
        if (path == null || path.isEmpty() || "/".equals(path)) {
            path = "/r.html";
        }
        StringBuilder out = new StringBuilder();
        out.append(scheme.toLowerCase()).append("://");
        if (host.indexOf(':') >= 0) {
            out.append('[').append(host).append(']');
        } else {
            out.append(host);
        }
        if (uri.getPort() >= 0) {
            out.append(':').append(uri.getPort());
        }
        out.append(path);
        return out.toString();
    }

    /** 基址非法时返回中文原因；合法返回 null。 */
    public static String validateBase(String base) {
        if (base == null || base.isBlank()) {
            return "请填写跳转页地址";
        }
        String expanded = expandBase(base);
        if (expanded == null || expanded.isEmpty()) {
            if (base.indexOf('?') >= 0 || base.indexOf('#') >= 0) {
                return "基址不要自带 ?参数或 #";
            }
            return "跳转页地址无效";
        }
        return null;
    }

    private static boolean hasHttpScheme(String s) {
        int i = s.indexOf("://");
        if (i <= 0 || i > 8) {
            return false;
        }
        String scheme = s.substring(0, i);
        return "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
    }

    public static String wrap(String base, String target) {
        String b = base.trim();
        while (b.endsWith("?") || b.endsWith("&") || b.endsWith("#")) {
            b = b.substring(0, b.length() - 1).trim();
        }
        return b + "?u=" + URLEncoder.encode(target, StandardCharsets.UTF_8);
    }
}
