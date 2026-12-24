# GsRoot

GsRoot 是一个只用手机就能拿到临时 Root 的 Android 应用：把**内核利用链**链接进
一个应用，使用者只需要在应用里完成无线调试配对，然后点一次按钮，就能看到利用过程，
并在成功后直接使用应用内的 uid 0 终端。不需要 PC、Termux 或 adb 命令行。

- 界面：Jetpack Compose + [Glasmio](https://github.com/NEORUAA/Glasmio)（iOS 27 液态玻璃复刻框架）。
- 利用链：
  - **内核链**（主力）：上游 [LSPosed/LSPrivilege](https://github.com/LSPosed/LSPrivilege)
    的 CVE-2026-43499 链。App 内置**全部 87 份内核档案**，覆盖 105 款机型；
    档案与机型表由 `scripts/sync_kernel_profiles.py` 从上游 release 同步，
    CI 会拒绝一份落后的档案集。
  - **自有链**：`GSvegetable/TimerRoot-vivo` 的 `ipa2453/` 目录，整条 CVE-2026-98260 的
    版本目录都在应用里可切换；其中 **V19.1** 是实机跑通 uid=0 的那一个。
- 结果：内存态临时 root（uid=0），**重启即失效**；不含完整 capability、KernelSU 集成与重启持久化。

## 适用范围

| 项目 | 值 |
| --- | --- |
| 内核链机型 | 105 款机型 / 87 份内置内核档案（按 `uname -r` 精确匹配） |
| 自有链机型 | vivo iQOO Pad 2（iPA2453 / DPD2345） |
| 内核 | `5.10.209` … `6.12.38`（Android 12 – 16，含 16KB 页 `-4k` 变体） |
| Android | 12 及以上（`minSdk 31`，AGSL 折射需要 API 33） |
| ABI | 仅 `arm64-v8a` |

执行只看内核：设备上的 `uname -r` 命中一份内置档案即可执行，机型名只用于显示与
手册式核对。没有内置档案的内核会被直接拒绝，此时尚未向设备写入任何东西。

## 仓库结构

| 路径 | 说明 |
| --- | --- |
| `app/` | 应用模块：界面（`ui/`）、root 流程（`root/`）、内置载荷（`assets/payload/`） |
| `adbpairing/` | 无线调试配对与 ADB TLS 客户端：上游 ADB/Shizuku starter 源码由脚本生成 |
| `third_party/Shizuku/` | 固定版本的 Shizuku 子模块（服务端 / starter / API / provider） |
| `scripts/` | 上游源码的身份改写与生成脚本 |
| `scripts/payload_manifest.py` | 载荷目录的唯一解析入口：下载与 APK 复核都读它 |
| `scripts/verify_apk_payloads.py` | 复核 APK 里每个载荷的 md5 与目录一致 |
| `scripts/sync_kernel_profiles.py` | 从上游 release 同步内核档案与机型表；`--check` 是 CI 的漂移检查 |
| `scripts/kernel_profile_bin.py` | 内核档案二进制格式的读取器，与上游的 C++ 解析器一一对应 |
| `scripts/kernel_profiles.json` | 同步脚本写下的机型表快照，便于比对与复核 |
| `scripts/verify_apk_profiles.py` | 复核 APK 里每一份内核档案：字节一致、且写着自己那份内核 |
| `root/GsImportedProfile.kt` | 用户自己导入的内核档案：只认档案里写着的那款内核 |
| `design/prototype.html` | 早先的界面探索（单文件，双击打开）；当前界面已按 Apple 的做法重做 |
| `.github/workflows/build-apk.yml` | CI：编译 debug APK 并复核载荷 md5 与内核档案 |
| `.github/workflows/build-release.yml` | 发布构建：R8 收缩、资源压缩与密钥签名 |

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
| `assets/payload/profiles/*.bin` | LSPosed/LSPrivilege 的 release 包（构建时同步） | 上游字节；每份档案自证它写的是哪款内核 |

### 内核档案的同步

内核链的机型表不是手工维护的清单，而是从上游 release 生成的文件：

```sh
python3 scripts/sync_kernel_profiles.py          # 取回上游档案，写入 assets，重写机型表
python3 scripts/sync_kernel_profiles.py --check  # 只报告差异，CI 用这个
```

上游新增一款内核，同步脚本就多一份档案、多一行机型表；机型表文件
(`root/GsGhostLockProfiles.kt`) 是生成物，不要手工改。CI 在编译前跑一次
`--check`，档案集落后于上游时直接拒绝构建。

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

# 3) 核对内核链引擎与上游一致，并打上 GsRoot 自己的补丁
python3 scripts/verify_engine_revision.py
python3 scripts/patch_engine.py

# 4) 编译

gradle --no-daemon --parallel :adbpairing:externalNativeBuildDebug :app:assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`。

发布构建走 `R8 + 资源压缩`，约 23 MB，签名密钥由构建的 secrets 提供。
密钥只做一次，不要进仓库：

```sh
bash scripts/make_release_keystore.sh
```

脚本会生成密钥并打印把它交给构建的命令。密钥丢了，就再也发不出能覆盖
已安装版本的包。

> debug APK 约 100 MB，其中约 78% 是未经收缩的 dex（21 个 dex 文件）：debug 构建
> 不做 R8，也不合并 dex。真正占地方的并不是载荷——整条 CVE-2026-98260 的载荷目录与
> 87 份内核档案压在一起只有约 15 MB。未使用的 SF Symbol 字体资产（75 MB）已在打包
> 阶段剔除。发布构建走 R8 + 资源压缩 + dex 合并，约 23 MB。

单元测试（纯 JVM，不需要设备）覆盖目录匹配与 UTF-8 流解码：

```sh
gradle --no-daemon :app:testDebugUnitTest
```

CI 会额外复核：包名与版本号、应用名、`lib/arm64-v8a/libadb.so` 与 `libshizuku.so`
存在且只有 arm64-v8a、关键类在 dex 内、两个载荷的 md5 与上表一致。

> 内核链引擎放在 `third_party/lsprivilege/src/`，内容与上游
> [LSPosed/LSPrivilege](https://github.com/LSPosed/LSPrivilege) 的某一个提交逐字节
> 一致，提交号记在 `third_party/lsprivilege/UPSTREAM_REVISION`。GsRoot 自己需要的改动是独立的一份补丁
> （`third_party/lsprivilege/patches/`），构建时打上；`scripts/verify_engine_revision.py` 会逐文件核对
> 这份副本与上游那一次提交完全一致，打不上补丁时构建直接失败。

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

- **获取 Root**：右上角挂着漏洞型号与当前构建号（CVE-2026-98260 19.1），构建号变化时
  数字会上下滚动；一行状态（就绪 / 未就绪 / 执行中 / 已授权 / 未完成），一张分组列表
  （无线调试、配对码、无线配对、权限四项前置状态，或执行阶段，或结果事实），一个主按钮，
  一个次要入口（执行范围 / 实时日志）。执行中用一条细进度条表示链路进度。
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
通知，点通知弹出的浮窗就盖在系统窗口上面填端口与配对码——和 Shizuku 一样的做法。

## 应用内流程

1. **身份门禁**：读取 `uname -r`、`ro.product.model`、`ro.product.device`、构建指纹、
   `id -u`；机型或内核不匹配立即停止。内核链以 `uname -r` 精确匹配一份内置档案，
   用户自己导入的档案优先于内置的那一份。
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
- debug APK 约 100 MB：里面绝大部分是未经收缩的 dex，debug 构建不做 R8，也不
  合并 dex。发布构建走 R8 与资源压缩，约 23 MB；签名密钥由构建的 secrets
  提供（`GSROOT_KEYSTORE` 等），没有密钥时产出未签名包。
- 内核档案只能覆盖上游已经发布的内核。要覆盖一款上游还没出的机器，需要自己提取
  偏移，然后在「设置」页导入那份档案：档案里写着自己那份内核，App 只会把它用在
  同一款内核上。

## 第三方

- [LSPosed/LSPrivilege](https://github.com/LSPosed/LSPrivilege) — **GPL-3.0-or-later**，
  内核链引擎与全部内置内核档案来自它。
- [Glasmio](https://github.com/NEORUAA/Glasmio) — Apache-2.0，iOS 27 液态玻璃 Compose 框架。
  `ui/GsTopTabs.kt` 与 `ui/GsNavigationTabMotion.kt` 是该框架 0.1.6 顶栏实现的移植版：
  尾端的搜索动作与侧栏动作都留着，玻璃背板、原生透镜与拖拽手感保持原样。
- [Shizuku](https://github.com/RikkaApps/Shizuku) — Apache-2.0，固定版本子模块。
- [Playfair Display](https://fonts.google.com/specimen/Playfair+Display) — OFL-1.1，字标字体。
- 上游 ADB pairing 客户端与 Shizuku starter 源码，Apache-2.0，随 `adbpairing/` 打包。

> 许可：应用打包了 GPL-3.0-or-later 的内核链代码与内核档案，因此整体以
> GPL-3.0-or-later 许可分发。许可全文与上游的出处声明随 APK 一起打包
> （`app/src/main/assets/licenses/`）。
