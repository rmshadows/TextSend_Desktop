# PC 端打包（`pack/`）

在 `TextSend_Desktop` 目录下跑。需要 **JDK 17+**（带 `jpackage`）和 **Maven**，都在 PATH 里。

产物都在 `dist/`。

## GitHub Actions

推送到 `dev` 或 `master` 会自动打四个平台。也可以 **Actions → Pack → Run workflow** 手动选平台。PR 不会触发。

可选平台：`all` / `linux`（amd64+arm64）/ `linux-amd64` / `linux-arm64` / `windows` / `macos`。各跑本机 `pack.sh` 或 `pack.bat`，**不能交叉编译**。

| 平台 | runner | 产物（Artifact，保留 14 天） |
|------|--------|------------------------------|
| Linux amd64 | **Ubuntu 24.04** x64 | `.jar`、绿色 `.tar.gz`、`*-linux-amd64-installer.deb`、`*-linux-amd64-installer-compat.deb` → `TextSend-linux-amd64` |
| Linux arm64 | **Ubuntu 24.04** arm64（`ubuntu-24.04-arm`） | 同上，架构为 `linux-arm64` → `TextSend-linux-arm64` |
| Windows | `windows-latest` | `.jar`、绿色 `.zip`、`*-windows-installer.exe`（WiX 3）→ `TextSend-windows` |
| macOS | `macos-latest` | `.jar`、绿色 `.tar.gz`、`*-macos-installer.dmg`（未签名）→ `TextSend-macos` |

**Linux /「Debian 多少」**：runner 是 **Ubuntu 24.04**，不是 Debian 安装盘。原版 `.deb` 的 Depends 由 jpackage **按打包机扫库名**（24.04 上常带 `libasound2t64`，和 **Debian 13** 一类命名接近）。另打的 `*-installer-compat.deb` 写死宽松 Depends（`libasound2 | libasound2t64`），给 Debian 12/13、Ubuntu 22.04/24.04。Fedora/Arch 请用绿色 `.tar.gz`。

**别人能不能下**：本仓库是 **公开** 的。任何人打开该次 Actions run 页面就能下 Artifact（一般要登录 GitHub），默认 **14 天过期**。

仓库根目录 `release.env` 分两个开关，都是 `0` 不发、`1` 发。`PUSH_RELEASE` 控制推送到 `dev` / `master` 打完发不发 Release（`0` 时 push 仍会打包，产物只留 Artifact）。`RELEASE_ENABLE` 控制手动 Run workflow 且平台选 `all` 时发不发。说明里写分支和提交（本仓库是 `dev` / `master`，没有 `main`）。

会发两个 tag。版本来自 `TextSendMain.VERSION`。`master` 的稳定版是 `v<版本>`，同版本覆盖并标成 latest。`dev` 的稳定版是 `v<版本>-dev`，同版本覆盖，不标 latest。滚动版仍是 `rolling-<UTC时间戳>-<分支>`，每次新建，不标 latest。

## 一键

**Linux / macOS（bash）：**

```bash
./pack/pack.sh
```

**Windows（cmd）：** 在 `TextSend_Desktop` 或 `pack\` 里执行都可以：

```bat
pack\pack.bat
```

或：

```bat
cd pack
pack.bat
```

也可以双击 `pack\pack.bat`。需要 JDK 17+ 和 Maven 已在 PATH 里。一键脚本打出的 `.exe` 走 **WiX 3**。JDK 24+ / WiX 5 见下节。

会打出 fat JAR、绿色目录（自带精简 JRE），再按**当前操作系统**打安装包：

| 你在哪台机器上跑 | 额外安装包 |
|------------------|------------|
| Linux（`pack.sh`） | `.deb`（Debian / Ubuntu） |
| macOS（`pack.sh`） | `.dmg` |
| Windows（`pack.bat`） | `.exe` 安装程序 |

**不能交叉编译。** Linux 上打不出 Windows 的 exe，也打不出 Mac 的 dmg。要哪种包，就在哪种系统上跑一遍。

## 分项脚本

Linux / macOS 用 `.sh`；Windows 用同名 `.bat`。

| 文件 | 用途 | 产物 | 在哪打 |
|------|------|------|--------|
| `common.sh` / `common.bat` | 被其它脚本引入：读版本号、路径、检查命令 | 无 | — |
| `pack-jar.sh` / `pack-jar.bat` | Maven shade，一个 fat JAR | `dist/Textsend_<版本>.jar` | 任意有 JDK+Maven 的系统 |
| `pack-appimage.sh` / `pack-appimage.bat` | **不是** Linux `.AppImage`。是 `jpackage --type app-image` 绿色目录 | Linux/mac：目录 + `.tar.gz`；Windows：`dist\TextSend\` + `.zip` | 目标系统 |
| `pack-deb.sh` | Debian 安装包 | `dist/*.deb` | **只能 Linux**（还要 `dpkg-deb`） |
| `pack-mac.sh` | macOS 磁盘镜像 | `dist/*.dmg` | **只能 macOS** |
| `pack-win.bat` | Windows 安装程序（**WiX 3**，`candle.exe` / `light.exe`） | `dist/*.exe` | **只能 Windows cmd** |
| `pack-win-wix5.bat` | Windows 安装程序（**WiX 4/5**，`wix.exe`，JDK 24+） | `dist/*.exe` | **只能 Windows cmd** |
| `pack-win-choose.bat` | 选 WiX 3 或 4/5，再转到上面两个脚本 | `dist/*.exe` | **只能 Windows cmd** |
| `pack.sh` / `pack.bat` | 上面几项按平台串起来（Windows 的 `.exe` 仍走 WiX 3） | 见上 | 见上 |

`pack.sh` / `pack.bat` 会设 `SKIP_JAR=1`，避免绿色目录 / 安装包再 Maven 一遍。

## Windows `.exe`（WiX 3 或 4/5）

jpackage 打 `.exe` 必须用 WiX，**不能交叉编译**。JDK **25 支持 WiX 4 和 WiX 5**（`wix.exe`），**不是 WiX 7**。JDK 23 及更早只有 WiX 3。

| 脚本 | WiX | JDK | 工具 |
|------|-----|-----|------|
| `pack.bat` / `pack-win.bat` | **3**（默认，保留） | 17+ | `candle.exe` + `light.exe` |
| `pack-win-wix5.bat` | **4/5** | **24+** | `wix.exe` |
| `pack-win-choose.bat` | 选 3 或 4/5 | 见上 | 转到上面两个脚本 |

**WiX 5（推荐直接跑这个，不要靠参数）：**

```bat
pack\pack-win-wix5.bat
```

PowerShell 里 `.\pack-win-choose.bat 5` **经常把 `5` 丢掉**，脚本会当成 WiX 3 去找 `candle.exe`。要选版本时用 cmd：

```bat
cmd /c pack-win-choose.bat 5
```

无参数的 `pack-win-choose.bat` 会出菜单。环境变量 `WIX_VER=3` 或 `5` 也可。

**装 WiX 3：** 官方安装器会设 `WIX`；或把 `wix311-binaries` 解压目录加到 PATH。`pack-win.bat` 会找 `%USERPROFILE%\Program\wix311-binaries`、WiX 3.14 / 3.11。本机若同时有 `wix.exe`，脚本会从**本次** PATH 里藏掉它，避免 JDK 24+ 的 jpackage 偷偷改用 WiX 5。

**装 WiX 5：**

```bat
dotnet tool install --global wix
wix extension add -g WixToolset.Util.wixext
wix extension add -g WixToolset.UI.wixext
```

缺那两个扩展时，`wix` 常直接 exit **144**。`jpackage` 没有「强制用 WiX 3」的开关：PATH 里有 `wix.exe` 就会优先 4/5。

`.bat` 在仓库里按 CRLF 保存（`.gitattributes`）。cmd 在仅 LF 的文件里，`call :标签` 常常第二次就报「找不到批处理标签」。

## 产物怎么用

- **JAR**：对方要装 Java 17+。`java -jar dist/Textsend_5.0.64.jar`（版本号随 `TextSendMain.VERSION`）
- **绿色目录**：解压即用，不必装系统 Java。见下「日常 / 调试启动器」。
- **deb 安装包**：`TextSend-<版本>-linux-<架构>-installer.deb` 按打包机依赖；`…-installer-compat.deb` 是兼容包。装一份即可，不要两个一起装。一般装到 `/opt`。开始菜单有两个入口：`textsend.desktop`（窗口）和 `textsend-cli.desktop`（终端）。Fedora / Arch 请用绿色 `.tar.gz`
- **安装包**：Windows `TextSend-<版本>-windows-installer.exe`，macOS `TextSend-<版本>-macos-installer.dmg`。Mac 的 dmg 未签名，可能要右键打开

### 日常 / 调试启动器

同一份绿色包（或安装包）里两个启动器，跑的都是里面的 `TextSend.jar`：

| 平台 | 日常 | 调试（终端看 `Log:` / 异常栈） |
|------|------|------|
| Windows | `TextSend\TextSend.exe`（无黑窗口） | `TextSend\TextSend-console.exe` |
| Linux | `TextSend/bin/TextSend`（deb：`/opt/textsend/bin/TextSend`） | `…/TextSend-console` |
| macOS | `TextSend.app` | `TextSend.app/Contents/MacOS/TextSend-console` |

日常用无控制台/GUI 那个即可。查二维码、启动问题时用调试那个。

自带 JRE 必须包含 **`jdk.charsets`**、**`jdk.httpserver`** 和 **`jdk.crypto.ec`**（各平台 jpackage 都 `--add-modules`）。ZXing 初始化会要 `EUC_JP`；精简 runtime 缺 `jdk.charsets` 时，jar（系统 JDK）能弹码，绿色包/安装包会静默失败。缺 `jdk.httpserver` 时网页桥起不来。缺 `jdk.crypto.ec` 时状态栏是 `EC KeyPairGenerator not available`，PIN 握手和临时授权都起不来。

### `.deb` 打两份

| 文件 | Depends | 给谁 |
|------|---------|------|
| `TextSend_<版本>-linux-<架构>-installer.deb` | jpackage **按打包机扫库名**（Debian 13 上会带 `libasound2t64`） | 和打包机同一代的 Debian / Ubuntu |
| `TextSend_<版本>-linux-<架构>-installer-compat.deb` | 写死 `libasound2 \| libasound2t64` 等宽松依赖（从原版解包改 Depends，不再二次 jpackage） | Debian 12 / 13、Ubuntu 22.04 / 24.04 |

内容一样，只是 control 不同。宽松模板在 `pack/jpackage-resources/control`，只在打 compat 时拷进临时 resource-dir。

`.deb` **不是**「任意 Linux 都能装」。Fedora / Arch 用绿色 `TextSend-*-linux-x64.tar.gz`。

配置文件：程序目录能写就写旁边的 `textsend.properties`；系统安装包写不了程序目录时，退回用户主目录 `.textsend.properties`。

## 图标

| 用途 | 文件 | 说明 |
|------|------|------|
| 打包（Linux deb / 绿色目录） | `other/icon.png` | `jpackage --icon` |
| 打包（Windows exe） | `other/icon.ico` | 已从 png 重新生成 |
| 打包（macOS dmg） | `other/icon.icns` | 打 dmg 时若无则从 png 自动生成 |
| 运行中窗口 / 任务栏 | `src/cn.rmshadows.TextSend/resources/icon.png` | 打进 fat JAR，`AppIcons` 加载 |

**fat JAR 文件本身**在文件管理器里仍是 Java 归档图标；运行后窗口和任务栏会有应用图标。`.deb` 菜单项来自 `pack/jpackage-resources/textsend.desktop`，打进 `/usr/share/applications/textsend.desktop`（不只靠 jpackage 的 `xdg-desktop-menu`）。

**GNOME 任务栏**：jpackage 默认 `.desktop` 不含 `StartupWMClass`，Dock 会显示通用 Java 图标。已用 `pack/jpackage-resources/TextSend.desktop`（`StartupWMClass=TextSend`）+ 运行时 `LinuxWmClass` 固定 WM_CLASS。改 deb 后需重装。

## 还没有的

- **Linux `.AppImage`**（单文件）：和现在的绿色目录不是一回事，没做
- **Windows `.msi`**：同样要 WiX；现在只打 `.exe`
- **macOS 签名 / 公证**：没有开发者证书就不做，本机用可以
- **rpm / 跨架构**（例如在 x64 上打 arm64）：jpackage 不做

## 依赖备忘

- 所有脚本：`java`（17+）、`mvn`
- 绿色目录和安装包：`jpackage`（JDK 里自带，PATH 要能找到）
- Windows `.exe`：要 WiX，见上「Windows `.exe`（WiX 3 或 4/5）」
- `.deb`：`dpkg-deb`
