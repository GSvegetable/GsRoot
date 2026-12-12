# GsRoot

GsRoot 是 vivo iQOO Pad 2（iPA2453 / DPD2345）的临时 Root 应用：把
**CVE-2026-98260** 利用链接进一个 Android 应用，使用者只需要在应用里完成无线调试配对，
然后点一次按钮，就能看到利用过程，并在成功后直接使用应用内的 uid 0 终端。不需要 PC、
Termux 或 adb 命令行。

- 界面：Jetpack Compose + [Glasmio](https://github.com/NEORUAA/Glasmio)（iOS 27 液态玻璃复刻框架）。
- 利用链：`GSvegetable/TimerRoot-vivo` 的 `ipa2453/` 目录，整条 CVE-2026-98260 的
  版本目录都在应用里可切换；其中 **V19.1** 是实机跑通 uid=0 的那一个。
- 结果：内存态临时 root（uid=0），**重启即失效**；不含完整 capability、KernelSU 集成与重启持久化。

## 适用范围

| 项目 | 值 |
| --- | --- |
| 机型 | vivo iQOO Pad 2（iPA2453 / DPD2345） |
| 内核 | `6.1.172-android14-11-maybe-dirty`（16k 页变体 `-4k` 亦可） |
| Android | 12 及以上（`minSdk 31`，AGSL 折射需要 API 33） |
| ABI | 仅 `arm64-v8a` |

其它机型会被应用内的身份门禁直接拒绝：此时尚未向设备写入任何东西。

## 仓库结构

| 路径 | 说明 |
| --- | --- |
| `app/` | 应用模块：界面（`ui/`）、root 流程（`root/`）、内置载荷（`assets/payload/`） |
| `adbpairing/` | 无线调试配对与 ADB TLS 客户端：上游 ADB/Shizuku starter 源码由脚本生成 |
| `third_party/Shizuku/` | 固定版本的 Shizuku 子模块（服务端 / starter / API / provider） |
| `scripts/` | 上游源码的身份改写与生成脚本 |
| `design/prototype.html` | 早先的界面探索（单文件，双击打开）；当前界面已按 Apple 的做法重做 |
| `.github/workflows/build-apk.yml` | CI：编译 debug APK 并复核载荷 md5 |

## 载荷与完整性

应用内置的是**整条 CVE-2026-98260 的版本目录**（v12 … v49），清单写在
`root/GsPayloadCatalogue.kt`：版本号、改了什么、在实机上走到哪一步、资产文件名与 md5。
构建时由 `scripts/fetch_payloads.py` 从 `TimerRoot-vivo` 取回每一个二进制，md5 与清单
不一致就直接失败；CI 再把 APK 里的每个文件解开重算一遍。

| 文件 | 来源 | 校验 |
| --- | --- | --- |
| `assets/payload/timer_vivo12 … timer_vivo49` | `TimerRoot-vivo` 的 `ipa2453/`（构建时下载） | 清单里的 md5，CI 逐个复核 |
| `assets/payload/timer.conf` | 本仓库（自有链的 kernel profile） | md5 `253d615fb2b1b48b5359441663fe6cc4` |
| `assets/payload/gsroot_bootstrap.sh` | 本仓库 | root 证明 + 持久 root 命令通道 |

> **不要**用 `TimerRoot-vivo` 主分支当前的 `ipa2453/timer.conf`（md5 `2a3a6ecc…`）替换它。
> 那份 profile 属于后来基于上游代码的链（`cred_req = 0xb8`），而自有链（v12–v27）需要的是
> 2026-12-05 那一版（`cred_req = 0xb0`），否则找不到 cred_jar 分配，一步都走不下去。
> v28 起是上游实现，kernel profile 直接编进了二进制，不需要 profile 文件。

两条命令行的差别由清单里的 `mode` 决定：自有链是
`--conf timer.conf --protocol 3 target|selfcheck|shell`，上游实现是 `build|ids|shell`。
应用在设备端会再校验一次二进制 md5，并且先执行只读的探针与自检，自检不通过就不执行利用。

## 构建

需要 JDK 21、Android SDK 37.1、NDK 29.0.13113456、CMake 3.31.0、Gradle 9.9.3。

```sh
# 1) 准备固定版本的 Shizuku 源码
git submodule update --init --recursive
bash scripts/apply-shizuku-identity.sh
bash scripts/prepare-adb-pairing.sh

# 2) 取回 CVE-2026-98260 的全部载荷（md5 与清单不符会失败）
python3 scripts/fetch_payloads.py

# 3) 编译
gradle --no-daemon --parallel :adbpairing:externalNativeBuildDebug :app:assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`。

> debug APK 约 130 MB：里面打包了完整的 Shizuku 服务端、内置 ADB 客户端、Compose 与
> Glasmio，加上整条 CVE-2026-98260 的载荷目录（约 47 MB），而且 debug 构建不做 R8 与
> 资源压缩。未使用的 SF Symbol 字体资产（75 MB）已在打包阶段剔除。发布版走 R8 + 资源
> 压缩后体积会低一个数量级。

CI 会额外复核：包名与版本号、应用名、`lib/arm64-v8a/libadb.so` 与 `libshizuku.so`
存在且只有 arm64-v8a、关键类在 dex 内、两个载荷的 md5 与上表一致。

> Shizuku 的嵌套 `api` 子模块在上游声明的是 SSH 地址。CI 与本地克隆都需要把
> `git@github.com:` 重写为 HTTPS：
> `git config --global url."https://github.com/".insteadOf "git@github.com:"`。

## 界面

导航完全交给框架自己的外壳：三个页签「root / 设备 / 设置」放在顶栏中央的
悬浮胶囊里，胶囊最前面是侧栏开关，点它会把整条顶栏形变成侧边的长菜单栏；菜单栏上半是
目的地，下半是 CVE-2026-98260 的版本目录，目录按「自带 Profile」与「上游实现」两条命令
线各自分段，收起时只留一行标题，展开时行从里面弹出来，选一个版本就把它设为待部署的
载荷，菜单随即收起。顶栏左侧是昼夜切换，右侧是三点按钮，展开为玻璃小菜单（分享诊断报告 /
检查 Root 通道 / 重启设备）。

顶栏不再贴着屏幕上缘：胶囊整体下移，留出一段顶部间距。胶囊尾端是搜索键，点它之后胶囊
让位，搜索框长在它原来的位置，下方是模糊搜索的结果——页面、38 个构建、设置项与设备
信息都在索引里，整词命中排在前面，只按顺序出现字符也算命中。

侧栏顶部不再写产品名与房间名，直接给出三样东西：漏洞型号（CVE-2026-98260）、分类
（内核利用链）与当前版本（版本号、状态与说明）。

展开后的长菜单不再是一块共用面板：框架画在菜单背后的底板被它身后的页面盖住，于是里面
是三个各自独立的浮层——左边是漏洞型号的胶囊，紧挨着右边是放大镜气泡，下面最大的一块是
版本目录（目的地、目录分段与当前构建）。放大镜点开后，漏洞型号那一颗会绕自己的横轴翻一
整圈（不是平着转），翻过来就变成输入框。菜单展开时点页面里任何没被控件拿走的地方，菜单
都会收回去，平板与手机一致。

顶栏与侧栏之间的转换由应用自己掌握，不再交给框架：顶栏里那颗玻璃**就是**落进侧栏里的那颗
玻璃，全程只画一次，只换位置。展开时它横着滑进侧栏的表头，被拉着走的时候顺着方向轻轻
拉长，落位时宽度收成侧栏那颗的宽度、材质从顶栏的玻璃换成侧栏自己的表面；顶栏在这段路上
把自己的玻璃让开、字先淡出，所以屏幕上任何时刻只有一块玻璃在飞。侧栏在它后面打开：放大
镜等玻璃走到大半才弹出，三个目的地一个接一个滑进来，版本目录从上面升起来。页面同时往右
让开一点（视差），上面蒙一层薄纱；返回键和点空白都能把侧栏收回去。

手机上顶栏只留胶囊：昼夜切换与三点按钮移到屏幕下缘（左右位置不变），胶囊因此拿回整宽，
页签标题不会被挤成省略号。系统状态栏按游戏的方式隐藏，整屏归应用。

昼夜切换是一道蒙版，而且两个方向不同：主题先换好，旧底色盖在上面。开启深色时，从被按下的
那个控件位置开出一个圆，新外观从那里长出来；关闭深色时，旧底色只留下以那个控件为心的
一个圆盘并向内收回，新外观从屏幕四周推进来。玻璃比系统默认更薄（着色更淡、色散更弱），
底下的内容看得更清楚。

三点菜单的展开状态单独放在自己的持有者里，不进应用状态：点开菜单只重画菜单本身，页面、
壁纸与导航外壳保持原样，因此没有等待也不会因为连点而错乱。展开动画仍是液态 morph——
菜单从按钮本身长出来。

页面标题由框架渲染，GsRoot 用 Playfair Display Black——1888 年伦敦气质的高对比 Didone
展示体，中文标题回落系统字体。

- **获取 Root**：顶部是 GsRoot 字标与应用版本，右上角挂着漏洞型号与当前构建号
  （CVE-2026-98260 19.1），构建号变化时数字会上下滚动；下面第一项就是「选择版本号」，
  点它把长菜单展开，在目录里挑一个构建；再往下是准备状态（无线调试、配对码、无线配对、
  权限四项前置状态，或执行阶段，或结果事实），一个主按钮，一个次要入口（执行范围 /
  实时日志）。执行中用一条细进度条表示链路进度。
- **设备**：硬件信息与诊断报告，可一键分享。
- **设置**：外观、关于（含「查看版本更新」，比较目录里最新的构建）、设备（含「状态强制刷新」，
  重新采集设备状态）。

文案是工具口吻：只陈述状态，不做引导式说明；内置服务一律叫「无线配对」，界面里不出现
Shizuku 字样。

每一步的表单、Root 终端、日志与风险说明，以及所有确认弹窗，都是同一块从整页上升起的
玻璃面板，页面在它后面变暗等待；主界面不堆叠。提示条（toast）则让页面朝它倾过去一点，
再从那个倾势里升起来；设置里的「状态强制刷新」让一道颜色横扫屏幕，刷新后的页面已经在
它背后。页签选中的透镜是框架自带的原生控件，一枚透镜在页签之间移动并放大经过的内容。

配对码不在自己的一屏里填：系统的「使用配对码配对设备」窗口会盖住一切，所以应用发一条
通知，通知自带输入框，配对码直接填在通知里发出去——和 Shizuku 一样的做法。无线调试页面
会把自己的配对端口用 mDNS 广播出来，应用顺手把它找出来，于是通知里只需要填配对码；
端口还没找到时通知会等着，那时的输入框收「端口 配对码」两段，点通知仍然会弹出浮窗，
端口与配对码都能手填。

无线调试那一页在系统设置里是一个 Fragment：宿主 Activity 没有导出，第三方可以请求的片段
清单里也没有它，所以没有哪条地址是稳的。应用不猜——先问系统有没有公开
`android.settings.WIRELESS_DEBUGGING_SETTINGS` 之类的 action，没有就翻设置应用里名字带
无线调试的导出 Activity，都没有才退回开发者选项；这次探测的每一条结果都写进诊断报告，
真机上哪条入口生效，看报告就知道。落到开发者选项时，「无线调试」在「调试」分组内，
应用把这条路径显示在准备步骤的下方。

## 应用内流程

1. **身份门禁**：读取 `uname -r`、`ro.product.model`、`ro.product.device`、构建指纹、
   `id -u`；机型或内核不匹配立即停止。
2. **载荷部署**：把当前选中的那个版本（连同它需要的 kernel profile）与引导脚本推到
   `/data/local/tmp`，分块 base64 传输（按 76 字节折行，pty 行规程上限），设备端再校验 md5。
3. **profile 自检**：只读探针与自检（自有链是 `target` / `selfcheck`，上游实现是 `build`）。
4. **利用**：按该版本的命令行进入交互式 root shell，独占一条 ADB 流。
5. **Root 会话**：成功后应用内终端接管该流，成为 uid 0 的交互式 shell；引导脚本另外
   建立 `/data/local/tmp/rootsh` 通道。

## 已知限制

- 成功结果是内存态的临时 root：uid=0，但 capability 只有 bounding set，SELinux 域仍是
  `u:r:shell:s0`（permissive）。
- 利用链会把 SELinux 切到 permissive 并停用 vivo 的反 root 探针，两者都要重启才恢复。
- 利用失败且内核仍持有失效 timer 节点时必须重启设备；应用会提示，不要连续重复执行。
- 无线调试端口在设备重启后会变化，需要重新读取并重新配对。
- 目前只产出 debug APK，尚未使用发布密钥签名。

## 第三方

- [Glasmio](https://github.com/NEORUAA/Glasmio) — Apache-2.0，iOS 27 液态玻璃 Compose 框架。
  `ui/GsTopTabs.kt` 与 `ui/GsNavigationTabMotion.kt` 是该框架 0.1.6 顶栏实现的移植版：
  尾端的搜索动作与侧栏动作都留着，玻璃背板、原生透镜与拖拽手感保持原样。
- [Shizuku](https://github.com/RikkaApps/Shizuku) — Apache-2.0，固定版本子模块。
- [Playfair Display](https://fonts.google.com/specimen/Playfair+Display) — OFL-1.1，字标字体。
- 上游 ADB pairing 客户端与 Shizuku starter 源码，Apache-2.0，随 `adbpairing/` 打包。
