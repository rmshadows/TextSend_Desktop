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
        String base = UserConfig.getWebBounceBase();
        if (validateBase(base) != null) {
            return null;
        }
        return wrap(base, lanPageUrl);
    }

    /** 基址非法时返回中文原因；合法返回 null。 */
    public static String validateBase(String base) {
        if (base == null || base.isBlank()) {
            return "请填写跳转页地址";
        }
        String s = base.trim();
        URI uri;
        try {
            uri = URI.create(s);
        } catch (Exception e) {
            return "跳转页地址无效";
        }
        String scheme = uri.getScheme();
        if (scheme == null || !"https".equalsIgnoreCase(scheme)) {
            return "跳转页须为 https://（相机才不拦）";
        }
        if (uri.getHost() == null || uri.getHost().isBlank()) {
            return "跳转页缺少主机名";
        }
        if (uri.getRawQuery() != null && !uri.getRawQuery().isBlank()) {
            return "基址不要自带 ?参数，程序会加 ?u=";
        }
        if (uri.getRawFragment() != null && !uri.getRawFragment().isBlank()) {
            return "基址不要带 #";
        }
        return null;
    }

    public static String wrap(String base, String target) {
        String b = base.trim();
        while (b.endsWith("?") || b.endsWith("&") || b.endsWith("#")) {
            b = b.substring(0, b.length() - 1).trim();
        }
        return b + "?u=" + URLEncoder.encode(target, StandardCharsets.UTF_8);
    }
}
