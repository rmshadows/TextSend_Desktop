package application;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.stream.Collectors;

/**
 * 用户配置：UI 缩放等。
 * 优先写在程序目录 textsend.properties（绿色版 / jar）；
 * 程序目录不可写（如 /opt 安装包）时，退回用户主目录下仅一份 .textsend.properties。
 * 不建 ~/.config 目录。
 */
public final class UserConfig {
    private static final String NAME = "textsend.properties";
    private static final String FALLBACK_NAME = ".textsend.properties";
    private static final Path LEGACY = Path.of(
            System.getProperty("user.home", "."), ".config", "textsend", "desktop.properties");
    private static final Path FILE = resolveConfigFile();

    private static float uiScale = 1.0f;
    /** 界面主题：default（经典）/ modern（现代）。默认 modern；置顶小窗不吃现代主题。 */
    private static String uiTheme = "modern";
    /** 界面语言：zh 或 en。默认中文，不跟随系统。 */
    private static String uiLang = "zh";
    private static int listenPort = 54300;
    /** 网页桥端口（A/B 共用；同时只开一档）。和 v1 的 54300 分开。 */
    private static int webBridgePort = 54301;
    /** 开启 A 时不再弹出未加密确认。 */
    private static boolean webBridgeASkipWarn = false;
    private static boolean preferMini = false;
    private static boolean followSymlinks = false;
    private static String listenIp = "";
    private static boolean autoStartServer = false;
    private static boolean customPinEnabled = false;
    private static String customPin = "";
    private static boolean rememberLastClient = false;
    private static boolean lanDiscover = false;
    /** 有连接时停止探测。默认开 */
    private static boolean lanDiscoverPause = true;
    /** 关了就不周期广播，只在收到客户端探测时回复 */
    private static boolean lanDiscoverAnnounce = true;
    /** 默认自动。手动时客户端要点「探测」才收一轮设备。 */
    private static boolean lanDiscoverAuto = true;
    private static int lanDiscoverPort = 54300;
    /** 默认开：探测 UDP 口跟连接 TCP 口（listenPort）相同，设置里探测端口框禁用 */
    private static boolean lanDiscoverPortFollowListen = true;
    /** 中键启动时的最大客户端数（左键仍为 1） */
    private static int maxClients = 7;
    /** 弹出窗口失焦即关（主窗口不关）。默认开。 */
    private static boolean popupsCloseOnFocusLost = true;
    /** 开：App 服务和网页桥同时只留一个。默认关。 */
    private static boolean webAppExclusive = false;
    /** app、web、all。默认 all：App 和网页都发。 */
    private static String sendTarget = "all";
    /** 同一 IP 每分钟最多几条授权请求（超出静默拒绝） */
    private static int authRatePerMin = 3;
    /** 拒绝后该 IP 冷却秒数（冷却期内静默拒绝）。默认 10。 */
    private static int authCooldownSec = 10;
    /** App 授权黑名单 IP（持久化）。不管兼容模式。 */
    private static final LinkedHashSet<String> authBlacklist = new LinkedHashSet<>();
    /** 兼容模式黑名单 IP（持久化）。不管 App。 */
    private static final LinkedHashSet<String> webBlacklist = new LinkedHashSet<>();
    /** 允许浏览器只开 IP:端口，用网页短码换会话。默认关。 */
    private static boolean webShortCodeEnabled = false;
    /** 周期更换网页短码（不踢已进页会话）。默认关。 */
    private static boolean webShortCodeRotate = false;
    /** 短码更换间隔（秒），10–1800，默认 180。界面单位另存。 */
    private static int webShortCodeRotateSec = 180;
    /** sec 或 min。实际间隔仍按秒存。 */
    private static String webShortCodeRotateUnit = "sec";
    /**
     * 兼容模式二维码经自建 HTTPS 跳转页打开（绕开 iOS 相机对 http:// 的手输）。
     * 默认关；需自备静态页，见仓库 web-bounce/。
     */
    private static boolean webBounceEnabled = false;
    /** 跳转页基址。可只存域名，读出来时已补成 https://域名/r.html。 */
    private static String webBounceBase = "";
    /** 服务端运行中周期更换 App PIN/二维码（不踢已连接）。默认关；与固定 PIN 互斥。 */
    private static boolean appPinRotate = false;
    /** App PIN 更换间隔（秒），10–1800，默认 30。界面单位另存。 */
    private static int appPinRotateSec = 30;
    /** sec 或 min。实际间隔仍按秒存。 */
    private static String appPinRotateUnit = "sec";
    /** 打开后，网页短码更换间隔跟 PIN 间隔，不再单独填。默认关。 */
    private static boolean appPinRotateSyncWeb = false;
    private static String clientHost = "";
    private static int clientPort = 54300;
    private static String clientPin = "";

    private UserConfig() {
    }

    /** jar 旁或 -Dtextsend.home（jpackage 的 $ROOTDIR）；IDE 用工作目录。 */
    private static Path resolveAppDir() {
        String home = System.getProperty("textsend.home");
        if (home != null && !home.isBlank()) {
            return Path.of(home.trim()).toAbsolutePath().normalize();
        }
        try {
            var src = UserConfig.class.getProtectionDomain().getCodeSource();
            if (src != null && src.getLocation() != null) {
                Path loc = Path.of(src.getLocation().toURI()).toAbsolutePath().normalize();
                if (Files.isRegularFile(loc) && loc.getFileName().toString().endsWith(".jar")) {
                    Path parent = loc.getParent();
                    if (parent != null) {
                        return parent;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return Path.of(System.getProperty("user.dir", ".")).toAbsolutePath().normalize();
    }

    private static Path resolveConfigFile() {
        Path dir = resolveAppDir();
        Path primary = dir.resolve(NAME);
        if (canWriteDir(dir)) {
            return primary;
        }
        Path fallback = Path.of(System.getProperty("user.home", "."), FALLBACK_NAME)
                .toAbsolutePath().normalize();
        System.err.println("程序目录不可写，配置使用主目录 " + FALLBACK_NAME);
        return fallback;
    }

    /** 配置文件所在目录。根证书放在这里的 textsend-ca，不建 ~/.config。 */
    public static Path configDirectory() {
        Path parent = FILE.getParent();
        if (parent != null) {
            return parent;
        }
        return Path.of(System.getProperty("user.dir", ".")).toAbsolutePath().normalize();
    }

    /** 只检查权限，不在系统目录里创建探测文件。 */
    private static boolean canWriteDir(Path dir) {
        try {
            if (Files.isDirectory(dir)) {
                return Files.isWritable(dir);
            }
            Path parent = dir.getParent();
            return parent != null && Files.isDirectory(parent) && Files.isWritable(parent);
        } catch (Exception e) {
            return false;
        }
    }

    public static void load() {
        migrateLegacyIfNeeded();
        if (!Files.isRegularFile(FILE)) {
            return;
        }
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(FILE)) {
            p.load(in);
            uiScale = parseScale(p.getProperty("uiScale", "1.0"));
            uiTheme = normalizeUiTheme(p.getProperty("uiTheme", "modern"));
            uiLang = normalizeUiLang(p.getProperty("uiLang", "zh"));
            listenPort = Integer.parseInt(p.getProperty("listenPort", "54300"));
            webBridgePort = parsePort(54301, p.getProperty("webBridgePort", "54301"));
            webBridgeASkipWarn = Boolean.parseBoolean(p.getProperty("webBridgeASkipWarn", "false"));
            preferMini = Boolean.parseBoolean(p.getProperty("preferMini", "false"));
            followSymlinks = Boolean.parseBoolean(p.getProperty("followSymlinks", "false"));
            listenIp = p.getProperty("listenIp", "").trim();
            autoStartServer = Boolean.parseBoolean(p.getProperty("autoStartServer", "false"));
            customPinEnabled = Boolean.parseBoolean(p.getProperty("customPinEnabled", "false"));
            customPin = p.getProperty("customPin", "").trim();
            if (!isValidPin(customPin)) {
                customPin = "";
            }
            rememberLastClient = Boolean.parseBoolean(p.getProperty("rememberLastClient", "false"));
            lanDiscover = Boolean.parseBoolean(p.getProperty("lanDiscover", "false"));
            lanDiscoverPause = Boolean.parseBoolean(p.getProperty("lanDiscoverPause", "true"));
            lanDiscoverAnnounce = Boolean.parseBoolean(p.getProperty("lanDiscoverAnnounce", "true"));
            lanDiscoverAuto = Boolean.parseBoolean(p.getProperty("lanDiscoverAuto", "true"));
            lanDiscoverPort = parsePort(54300, p.getProperty("lanDiscoverPort", "54300"));
            // 旧默认 54301 收成和连接相同的 54300。单独改过的端口不动。
            if (lanDiscoverPort == 54301) {
                lanDiscoverPort = 54300;
            }
            // 缺省 true；旧配置没有该键时跟默认一致
            lanDiscoverPortFollowListen = Boolean.parseBoolean(
                    p.getProperty("lanDiscoverPortFollowListen", "true"));
            maxClients = parseMaxClients(p.getProperty("maxClients", "7"));
            // 新键默认开。旧键 qrCloseOnFocusLost 每次保存都会写成 false，不沿用。
            String popupsClose = p.getProperty("popupsCloseOnFocusLost");
            popupsCloseOnFocusLost = popupsClose == null || Boolean.parseBoolean(popupsClose);
            webAppExclusive = Boolean.parseBoolean(p.getProperty("webAppExclusive", "false"));
            String target = p.getProperty("sendTarget", "all");
            if ("web".equals(target) || "app".equals(target) || "all".equals(target)) {
                sendTarget = target;
            } else {
                sendTarget = "all";
            }
            authRatePerMin = parseBoundedInt(p.getProperty("authRatePerMin", "3"), 3, 1, 60);
            authCooldownSec = parseBoundedInt(p.getProperty("authCooldownSec", "10"), 10, 0, 86400);
            authBlacklist.clear();
            authBlacklist.addAll(parseBlacklist(p.getProperty("authBlacklist", "")));
            webBlacklist.clear();
            webBlacklist.addAll(parseBlacklist(p.getProperty("webBlacklist", "")));
            webShortCodeEnabled = Boolean.parseBoolean(p.getProperty("webShortCodeEnabled", "false"));
            webShortCodeRotate = Boolean.parseBoolean(p.getProperty("webShortCodeRotate", "false"));
            String shortSecRaw = p.getProperty("webShortCodeRotateSec");
            if (shortSecRaw != null && !shortSecRaw.isBlank()) {
                webShortCodeRotateSec = parseBoundedInt(shortSecRaw, 180, 10, 1800);
            } else {
                // 旧版按分钟存 webShortCodeRotateMin，迁成秒
                int oldMin = parseBoundedInt(p.getProperty("webShortCodeRotateMin", "3"), 3, 1, 5);
                webShortCodeRotateSec = parseBoundedInt(Integer.toString(oldMin * 60), 180, 10, 1800);
            }
            webShortCodeRotateUnit = "min".equals(p.getProperty("webShortCodeRotateUnit", "sec")) ? "min" : "sec";
            webBounceEnabled = Boolean.parseBoolean(p.getProperty("webBounceEnabled", "false"));
            webBounceBase = normalizeBounceBase(p.getProperty("webBounceBase", ""));
            appPinRotate = Boolean.parseBoolean(p.getProperty("appPinRotate", "false"));
            String secRaw = p.getProperty("appPinRotateSec");
            if (secRaw != null && !secRaw.isBlank()) {
                appPinRotateSec = parseBoundedInt(secRaw, 30, 10, 1800);
            } else {
                // 旧版按分钟存 appPinRotateMin，迁成秒
                int oldMin = parseBoundedInt(p.getProperty("appPinRotateMin", "3"), 3, 1, 5);
                appPinRotateSec = parseBoundedInt(Integer.toString(oldMin * 60), 30, 10, 1800);
            }
            appPinRotateUnit = "min".equals(p.getProperty("appPinRotateUnit", "sec")) ? "min" : "sec";
            appPinRotateSyncWeb = Boolean.parseBoolean(p.getProperty("appPinRotateSyncWeb", "false"));
            if (customPinEnabled) {
                appPinRotate = false;
            }
            clientHost = p.getProperty("clientHost", "").trim();
            clientPort = parsePort(54300, p.getProperty("clientPort", "54300"));
            clientPin = p.getProperty("clientPin", "").trim();
            if (!isValidPin(clientPin)) {
                clientPin = "";
            }
        } catch (Exception e) {
            System.err.println("读取配置失败: " + e.getMessage());
        }
    }

    public static void save() {
        try {
            Path dir = FILE.getParent();
            if (dir != null) {
                Files.createDirectories(dir);
            }
            Properties p = new Properties();
            p.setProperty("uiScale", Float.toString(uiScale));
            p.setProperty("uiTheme", uiTheme);
            p.setProperty("uiLang", uiLang);
            p.setProperty("listenPort", Integer.toString(listenPort));
            p.setProperty("webBridgePort", Integer.toString(webBridgePort));
            p.setProperty("webBridgeASkipWarn", Boolean.toString(webBridgeASkipWarn));
            p.setProperty("preferMini", Boolean.toString(preferMini));
            p.setProperty("followSymlinks", Boolean.toString(followSymlinks));
            p.setProperty("listenIp", listenIp == null ? "" : listenIp);
            p.setProperty("autoStartServer", Boolean.toString(autoStartServer));
            p.setProperty("customPinEnabled", Boolean.toString(customPinEnabled));
            p.setProperty("customPin", customPin == null ? "" : customPin);
            p.setProperty("rememberLastClient", Boolean.toString(rememberLastClient));
            p.setProperty("lanDiscover", Boolean.toString(lanDiscover));
            p.setProperty("lanDiscoverPause", Boolean.toString(lanDiscoverPause));
            p.setProperty("lanDiscoverAnnounce", Boolean.toString(lanDiscoverAnnounce));
            p.setProperty("lanDiscoverAuto", Boolean.toString(lanDiscoverAuto));
            p.setProperty("lanDiscoverPort", Integer.toString(lanDiscoverPort));
            p.setProperty("lanDiscoverPortFollowListen", Boolean.toString(lanDiscoverPortFollowListen));
            p.setProperty("maxClients", Integer.toString(maxClients));
            p.setProperty("popupsCloseOnFocusLost", Boolean.toString(popupsCloseOnFocusLost));
            p.setProperty("webAppExclusive", Boolean.toString(webAppExclusive));
            p.setProperty("sendTarget", sendTarget);
            p.setProperty("authRatePerMin", Integer.toString(authRatePerMin));
            p.setProperty("authCooldownSec", Integer.toString(authCooldownSec));
            p.setProperty("authBlacklist", String.join(",", authBlacklist));
            p.setProperty("webBlacklist", String.join(",", webBlacklist));
            p.setProperty("webShortCodeEnabled", Boolean.toString(webShortCodeEnabled));
            p.setProperty("webShortCodeRotate", Boolean.toString(webShortCodeRotate));
            p.setProperty("webShortCodeRotateSec", Integer.toString(webShortCodeRotateSec));
            p.setProperty("webShortCodeRotateUnit", webShortCodeRotateUnit);
            p.setProperty("webBounceEnabled", Boolean.toString(webBounceEnabled));
            p.setProperty("webBounceBase", webBounceBase == null ? "" : webBounceBase);
            p.setProperty("appPinRotate", Boolean.toString(appPinRotate));
            p.setProperty("appPinRotateSec", Integer.toString(appPinRotateSec));
            p.setProperty("appPinRotateUnit", appPinRotateUnit);
            p.setProperty("appPinRotateSyncWeb", Boolean.toString(appPinRotateSyncWeb));
            p.setProperty("clientHost", clientHost == null ? "" : clientHost);
            p.setProperty("clientPort", Integer.toString(clientPort));
            p.setProperty("clientPin", clientPin == null ? "" : clientPin);
            try (OutputStream out = Files.newOutputStream(FILE)) {
                p.store(out, "TextSend Desktop");
            }
        } catch (IOException e) {
            System.err.println("保存配置失败: " + e.getMessage());
        }
    }

    /** 若新位置还没有文件，把以前写在 ~/.config 的配置搬过来，并清掉旧文件。 */
    private static void migrateLegacyIfNeeded() {
        if (Files.isRegularFile(FILE) || !Files.isRegularFile(LEGACY)) {
            return;
        }
        try {
            Path dir = FILE.getParent();
            if (dir != null) {
                Files.createDirectories(dir);
            }
            Files.copy(LEGACY, FILE);
            Files.deleteIfExists(LEGACY);
            Path oldDir = LEGACY.getParent();
            if (oldDir != null) {
                try (var stream = Files.list(oldDir)) {
                    if (stream.findAny().isEmpty()) {
                        Files.deleteIfExists(oldDir);
                    }
                }
            }
            System.err.println("已迁移旧配置");
        } catch (Exception e) {
            System.err.println("迁移旧配置失败: " + e.getMessage());
        }
    }

    public static Path getFile() {
        return FILE;
    }

    /** 全部偏好回到出厂值并写盘。探测若开着会停掉。不碰正在跑的服务端口。 */
    public static void resetToDefaults() {
        boolean wasDiscover = lanDiscover;
        uiScale = 1.0f;
        uiTheme = "modern";
        uiLang = "zh";
        listenPort = 54300;
        webBridgePort = 54301;
        webBridgeASkipWarn = false;
        preferMini = false;
        followSymlinks = false;
        listenIp = "";
        autoStartServer = false;
        customPinEnabled = false;
        customPin = "";
        rememberLastClient = false;
        lanDiscover = false;
        lanDiscoverPause = true;
        lanDiscoverAnnounce = true;
        lanDiscoverAuto = true;
        lanDiscoverPort = 54300;
        lanDiscoverPortFollowListen = true;
        maxClients = 7;
        popupsCloseOnFocusLost = true;
        webAppExclusive = false;
        sendTarget = "all";
        authRatePerMin = 3;
        authCooldownSec = 10;
        authBlacklist.clear();
        webBlacklist.clear();
        webShortCodeEnabled = false;
        webShortCodeRotate = false;
        webShortCodeRotateSec = 180;
        webShortCodeRotateUnit = "sec";
        webBounceEnabled = false;
        webBounceBase = "";
        appPinRotate = false;
        appPinRotateSec = 30;
        appPinRotateUnit = "sec";
        appPinRotateSyncWeb = false;
        clientHost = "";
        clientPort = 54300;
        clientPin = "";
        save();
        if (wasDiscover) {
            LanDiscover.halt();
        }
    }

    public static float getUiScale() {
        return uiScale;
    }

    /** 主界面主题：modern 或 default。未知值当 modern。 */
    public static String getUiTheme() {
        return normalizeUiTheme(uiTheme);
    }

    public static boolean isModernTheme() {
        return "modern".equals(getUiTheme());
    }

    public static String getUiLang() {
        return normalizeUiLang(uiLang);
    }

    public static boolean isEnglish() {
        return "en".equals(getUiLang());
    }

    public static void setUiLang(String lang) {
        String next = normalizeUiLang(lang);
        if (next.equals(uiLang)) {
            return;
        }
        uiLang = next;
        save();
    }

    private static String normalizeUiLang(String raw) {
        return raw != null && "en".equalsIgnoreCase(raw.trim()) ? "en" : "zh";
    }

    public static void setUiTheme(String theme) {
        String next = normalizeUiTheme(theme);
        if (next.equals(uiTheme)) {
            return;
        }
        uiTheme = next;
        save();
    }

    /** 只有显式 default 才是经典，其余（含空）都是现代。 */
    private static String normalizeUiTheme(String raw) {
        if (raw != null && "default".equalsIgnoreCase(raw.trim())) {
            return "default";
        }
        return "modern";
    }

    public static void setUiScale(float scale) {
        uiScale = parseScale(Float.toString(scale));
        save();
    }

    public static int getListenPort() {
        return listenPort;
    }

    public static int getWebBridgePort() {
        return webBridgePort;
    }

    public static void setWebBridgePort(int port) {
        if (port < 1 || port > 65535) {
            return;
        }
        webBridgePort = port;
        save();
    }

    public static boolean isWebBridgeASkipWarn() {
        return webBridgeASkipWarn;
    }

    public static void setWebBridgeASkipWarn(boolean v) {
        webBridgeASkipWarn = v;
        save();
    }

    public static void setListenPort(int port) {
        int next = port >= 1 && port <= 65535 ? port : 54300;
        boolean changed = listenPort != next;
        listenPort = next;
        if (lanDiscoverPortFollowListen) {
            lanDiscoverPort = listenPort;
        }
        save();
        if (changed && lanDiscoverPortFollowListen && lanDiscover) {
            LanDiscover.boot();
        }
    }

    public static boolean isPreferMini() {
        return preferMini;
    }

    public static void setPreferMini(boolean mini) {
        preferMini = mini;
        save();
    }

    public static boolean isFollowSymlinks() {
        return followSymlinks;
    }

    public static void setFollowSymlinks(boolean v) {
        followSymlinks = v;
        save();
    }

    public static String getListenIp() {
        return listenIp == null ? "" : listenIp;
    }

    public static void setListenIp(String ip) {
        listenIp = ip == null ? "" : ip.trim();
        save();
    }

    public static boolean isAutoStartServer() {
        return autoStartServer;
    }

    public static void setAutoStartServer(boolean v) {
        autoStartServer = v;
        save();
    }

    public static boolean isCustomPinEnabled() {
        return customPinEnabled;
    }

    public static void setCustomPinEnabled(boolean v) {
        if (customPinEnabled == v) {
            return;
        }
        customPinEnabled = v;
        if (v) {
            appPinRotate = false;
        }
        save();
    }

    public static String getCustomPin() {
        return customPin == null ? "" : customPin;
    }

    public static void setCustomPin(String pin) {
        String s = pin == null ? "" : pin.trim();
        if (!s.isEmpty() && !isValidPin(s)) {
            return;
        }
        customPin = s;
        save();
    }

    public static boolean isValidPin(String pin) {
        return pin != null && pin.matches("\\d{8}");
    }

    public static boolean isRememberLastClient() {
        return rememberLastClient;
    }

    public static void setRememberLastClient(boolean v) {
        rememberLastClient = v;
        save();
    }

    public static boolean isLanDiscover() {
        return lanDiscover;
    }

    public static void setLanDiscover(boolean v) {
        lanDiscover = v;
        save();
        if (v) {
            LanDiscover.boot();
        } else {
            LanDiscover.halt();
        }
    }

    public static boolean isLanDiscoverAnnounce() {
        return lanDiscoverAnnounce;
    }

    public static void setLanDiscoverAnnounce(boolean v) {
        lanDiscoverAnnounce = v;
        save();
    }

    public static boolean isLanDiscoverAuto() {
        return lanDiscoverAuto;
    }

    public static void setLanDiscoverAuto(boolean v) {
        if (lanDiscoverAuto == v) {
            return;
        }
        lanDiscoverAuto = v;
        save();
        LanDiscover.noteModeChanged();
    }

    public static boolean isLanDiscoverPause() {
        return lanDiscoverPause;
    }

    public static void setLanDiscoverPause(boolean v) {
        lanDiscoverPause = v;
        save();
    }

    public static boolean isLanDiscoverPortFollowListen() {
        return lanDiscoverPortFollowListen;
    }

    public static void setLanDiscoverPortFollowListen(boolean v) {
        if (lanDiscoverPortFollowListen == v) {
            return;
        }
        lanDiscoverPortFollowListen = v;
        if (v) {
            lanDiscoverPort = listenPort >= 1 && listenPort <= 65535 ? listenPort : 54300;
        }
        save();
        if (lanDiscover) {
            LanDiscover.boot();
        }
    }

    public static int getLanDiscoverPort() {
        if (lanDiscoverPortFollowListen) {
            return listenPort >= 1 && listenPort <= 65535 ? listenPort : 54300;
        }
        return lanDiscoverPort >= 1 && lanDiscoverPort <= 65535 ? lanDiscoverPort : 54300;
    }

    public static boolean setLanDiscoverPort(int port) {
        if (port < 1 || port > 65535) {
            return false;
        }
        if (lanDiscoverPortFollowListen) {
            // 跟随模式下改探测口无效；实际口始终等于连接口
            return true;
        }
        if (lanDiscoverPort == port) {
            return true;
        }
        lanDiscoverPort = port;
        save();
        if (lanDiscover) {
            LanDiscover.boot();
        }
        return true;
    }

    public static int getMaxClients() {
        return maxClients >= 1 && maxClients <= 64 ? maxClients : 7;
    }

    public static boolean setMaxClients(int n) {
        if (n < 1 || n > 64) {
            return false;
        }
        if (maxClients == n) {
            return true;
        }
        maxClients = n;
        save();
        return true;
    }

    public static boolean isPopupsCloseOnFocusLost() {
        return popupsCloseOnFocusLost;
    }

    public static void setPopupsCloseOnFocusLost(boolean v) {
        popupsCloseOnFocusLost = v;
        save();
    }

    public static boolean isWebAppExclusive() {
        return webAppExclusive;
    }

    public static void setWebAppExclusive(boolean v) {
        webAppExclusive = v;
        save();
    }

    /** app、web 或 all。 */
    public static String getSendTarget() {
        return sendTarget;
    }

    public static int getSendTargetIndex() {
        if ("web".equals(sendTarget)) {
            return 1;
        }
        if ("all".equals(sendTarget)) {
            return 2;
        }
        return 0;
    }

    public static void setSendTargetIndex(int index) {
        sendTarget = index == 1 ? "web" : (index == 2 ? "all" : "app");
        save();
    }

    public static int getAuthRatePerMin() {
        return authRatePerMin >= 1 && authRatePerMin <= 60 ? authRatePerMin : 3;
    }

    public static boolean setAuthRatePerMin(int n) {
        if (n < 1 || n > 60) {
            return false;
        }
        if (authRatePerMin == n) {
            return true;
        }
        authRatePerMin = n;
        save();
        return true;
    }

    public static int getAuthCooldownSec() {
        return Math.max(0, Math.min(86400, authCooldownSec));
    }

    public static boolean setAuthCooldownSec(int sec) {
        if (sec < 0 || sec > 86400) {
            return false;
        }
        if (authCooldownSec == sec) {
            return true;
        }
        authCooldownSec = sec;
        save();
        return true;
    }

    public static List<String> getAuthBlacklist() {
        return Collections.unmodifiableList(new ArrayList<>(authBlacklist));
    }

    public static String getAuthBlacklistText() {
        return String.join("\n", authBlacklist);
    }

    public static boolean isAuthBlacklisted(String host) {
        String h = normalizeHost(host);
        return !h.isEmpty() && authBlacklist.contains(h);
    }

    public static void addAuthBlacklist(String host) {
        String h = normalizeHost(host);
        if (h.isEmpty() || !authBlacklist.add(h)) {
            return;
        }
        save();
    }

    public static void removeAuthBlacklist(String host) {
        String h = normalizeHost(host);
        if (h.isEmpty() || !authBlacklist.remove(h)) {
            return;
        }
        save();
    }

    /** 用多行/逗号文本整体替换黑名单。 */
    public static void setAuthBlacklistText(String text) {
        LinkedHashSet<String> next = new LinkedHashSet<>(parseBlacklist(text == null ? "" : text));
        if (next.equals(authBlacklist)) {
            return;
        }
        authBlacklist.clear();
        authBlacklist.addAll(next);
        save();
    }

    public static List<String> getWebBlacklist() {
        return Collections.unmodifiableList(new ArrayList<>(webBlacklist));
    }

    public static boolean isWebBlacklisted(String host) {
        String h = normalizeHost(host);
        return !h.isEmpty() && webBlacklist.contains(h);
    }

    public static void addWebBlacklist(String host) {
        String h = normalizeHost(host);
        if (h.isEmpty() || !webBlacklist.add(h)) {
            return;
        }
        save();
    }

    /** 用多行/逗号文本整体替换兼容模式黑名单。 */
    public static void setWebBlacklistText(String text) {
        LinkedHashSet<String> next = new LinkedHashSet<>(parseBlacklist(text == null ? "" : text));
        if (next.equals(webBlacklist)) {
            return;
        }
        webBlacklist.clear();
        webBlacklist.addAll(next);
        save();
    }

    public static boolean isWebShortCodeEnabled() {
        return webShortCodeEnabled;
    }

    public static void setWebShortCodeEnabled(boolean v) {
        if (webShortCodeEnabled == v) {
            return;
        }
        webShortCodeEnabled = v;
        save();
    }

    public static boolean isWebShortCodeRotate() {
        return webShortCodeRotate;
    }

    public static void setWebShortCodeRotate(boolean v) {
        if (webShortCodeRotate == v) {
            return;
        }
        webShortCodeRotate = v;
        save();
    }

    public static int getWebShortCodeRotateSec() {
        return webShortCodeRotateSec >= 10 && webShortCodeRotateSec <= 1800 ? webShortCodeRotateSec : 180;
    }

    public static String getWebShortCodeRotateUnit() {
        return "min".equals(webShortCodeRotateUnit) ? "min" : "sec";
    }

    public static void setWebShortCodeRotateUnit(String unit) {
        String next = "min".equals(unit) ? "min" : "sec";
        if (next.equals(webShortCodeRotateUnit)) {
            return;
        }
        webShortCodeRotateUnit = next;
        save();
    }

    public static boolean isAppPinRotateSyncWeb() {
        return appPinRotateSyncWeb;
    }

    public static void setAppPinRotateSyncWeb(boolean v) {
        if (appPinRotateSyncWeb == v) {
            return;
        }
        appPinRotateSyncWeb = v;
        save();
    }

    /** 短码倒计时用的秒数。同步开着时跟 PIN 间隔。 */
    public static int getWebShortCodePeriodSec() {
        return appPinRotateSyncWeb ? getAppPinRotateSec() : getWebShortCodeRotateSec();
    }

    public static boolean setWebShortCodeRotateSec(int sec) {
        if (sec < 10 || sec > 1800) {
            return false;
        }
        if (webShortCodeRotateSec == sec) {
            return true;
        }
        webShortCodeRotateSec = sec;
        save();
        return true;
    }

    public static boolean isWebBounceEnabled() {
        return webBounceEnabled;
    }

    public static void setWebBounceEnabled(boolean v) {
        if (webBounceEnabled == v) {
            return;
        }
        webBounceEnabled = v;
        save();
    }

    public static String getWebBounceBase() {
        return webBounceBase == null ? "" : webBounceBase;
    }

    /**
     * 写入跳转基址。空串表示清空。可只写域名，会补成 https://域名/r.html。非法返回 false 且不改动。
     */
    public static boolean setWebBounceBase(String raw) {
        String next = normalizeBounceBase(raw);
        if (next.isEmpty()) {
            if (webBounceBase.isEmpty()) {
                return true;
            }
            webBounceBase = "";
            save();
            return true;
        }
        if (WebBounce.validateBase(next) != null) {
            return false;
        }
        if (next.equals(webBounceBase)) {
            return true;
        }
        webBounceBase = next;
        save();
        return true;
    }

    static String normalizeBounceBase(String raw) {
        String expanded = WebBounce.expandBase(raw);
        if (expanded != null) {
            return expanded;
        }
        return raw == null ? "" : raw.trim();
    }

    public static boolean isAppPinRotate() {
        return appPinRotate && !customPinEnabled;
    }

    public static void setAppPinRotate(boolean v) {
        boolean next = v && !customPinEnabled;
        if (appPinRotate == next) {
            return;
        }
        appPinRotate = next;
        save();
    }

    public static int getAppPinRotateSec() {
        return appPinRotateSec >= 10 && appPinRotateSec <= 1800 ? appPinRotateSec : 30;
    }

    public static String getAppPinRotateUnit() {
        return "min".equals(appPinRotateUnit) ? "min" : "sec";
    }

    public static void setAppPinRotateUnit(String unit) {
        String next = "min".equals(unit) ? "min" : "sec";
        if (next.equals(appPinRotateUnit)) {
            return;
        }
        appPinRotateUnit = next;
        save();
    }

    /** 秒：10–1800。分钟：1–30，不足 1 分钟请改用秒。合法返回 null。 */
    public static String pinRotateReject(int raw, boolean minutes) {
        if (minutes) {
            if (raw < 1) {
                return Lang.t("minimum_is_1_minute_use_seconds_for_less");
            }
            if (raw > 30) {
                return Lang.t("maximum_is_30_minutes");
            }
            return null;
        }
        if (raw < 10) {
            return Lang.t("minimum_is_10_seconds");
        }
        if (raw > 1800) {
            return Lang.t("maximum_is_30_minutes_1800_seconds");
        }
        return null;
    }

    public static boolean setAppPinRotateSec(int sec) {
        if (sec < 10 || sec > 1800) {
            return false;
        }
        if (appPinRotateSec == sec) {
            return true;
        }
        appPinRotateSec = sec;
        save();
        return true;
    }

    private static int parseMaxClients(String raw) {
        return parseBoundedInt(raw, 7, 1, 64);
    }

    private static int parseBoundedInt(String raw, int fallback, int min, int max) {
        try {
            int n = Integer.parseInt(raw.trim());
            if (n >= min && n <= max) {
                return n;
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    private static List<String> parseBlacklist(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split("[,;\\s]+"))
                .map(UserConfig::normalizeHost)
                .filter(s -> !s.isEmpty())
                .distinct()
                .collect(Collectors.toList());
    }

    private static String normalizeHost(String host) {
        if (host == null) {
            return "";
        }
        String h = host.trim();
        if (h.startsWith("[") && h.endsWith("]") && h.length() > 2) {
            h = h.substring(1, h.length() - 1);
        }
        if (h.length() > 7 && h.regionMatches(true, 0, "::ffff:", 0, 7)) {
            h = h.substring(7);
        }
        return h.toLowerCase(Locale.ROOT);
    }

    public static String getClientHost() {
        return clientHost == null ? "" : clientHost;
    }

    public static int getClientPort() {
        return clientPort;
    }

    public static String getClientPin() {
        return clientPin == null ? "" : clientPin;
    }

    public static void setClientConnection(String host, int port, String pin) {
        clientHost = host == null ? "" : host.trim();
        clientPort = port >= 1 && port <= 65535 ? port : 54300;
        String s = pin == null ? "" : pin.trim();
        clientPin = isValidPin(s) ? s : "";
        save();
    }

    public static void clearClientConnection() {
        clientHost = "";
        clientPort = 54300;
        clientPin = "";
        save();
    }

    private static int parsePort(int fallback, String raw) {
        try {
            int port = Integer.parseInt(raw.trim());
            if (port >= 1 && port <= 65535) {
                return port;
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    /** 按缩放换算像素 */
    public static int s(int px) {
        return Math.max(1, Math.round(px * uiScale));
    }

    public static float sf(float px) {
        return px * uiScale;
    }

    private static float parseScale(String raw) {
        try {
            float v = Float.parseFloat(raw.trim());
            if (v < 0.5f) {
                return 0.5f;
            }
            if (v > 3.0f) {
                return 3.0f;
            }
            return Math.round(v * 1000f) / 1000f;
        } catch (Exception e) {
            return 1.0f;
        }
    }
}
