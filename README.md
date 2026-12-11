# GsRoot

GsRoot 是 vivo iQOO Pad 2（iPA2453 / DPD2345）的临时 Root 应用：把已经实机验证过的
**V19.1** 利用链接进一个 Android 应用，使用者只需要在应用里完成无线调试配对，然后点
一次按钮，就能看到利用过程，并在成功后直接使用应用内的 uid 0 终端。不需要 PC、
Termux 或 adb 命令行。

- 界面：Jetpack Compose + [Glasmio](https://github.com/NEORUAA/Glasmio)（iOS 27 液态玻璃复刻框架）。
- 利用链：`GSvegetable/TimerRoot-vivo` 的 `ipa2453/timer_vivo19`（V19.1）。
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

| 文件 | 来源 | 校验 |
| --- | --- | --- |
| `assets/payload/timer_vivo19` | `TimerRoot-vivo` 的 `ipa2453/timer_vivo19`（V19.1） | md5 `14cad18d7895ffc2cbf35c9b262288b9` |
| `assets/payload/timer.conf` | V19.1 实机验证时使用的 kernel profile | md5 `253d615fb2b1b48b5359441663fe6cc4` |
| `assets/payload/gsroot_bootstrap.sh` | 本仓库 | root 证明 + 持久 root 命令通道 |

> **不要**用 `TimerRoot-vivo` 主分支当前的 `ipa2453/timer.conf`（md5 `2a3a6ecc…`）替换它。
> 那份 profile 属于后来基于上游代码的链（`cred_req = 0xb8`），而 V19.1 需要的是
> 2026-12-05 那一版（`cred_req = 0xb0`），否则找不到 cred_jar 分配，一步都走不下去。
> CI 会复核 APK 内这两个 md5。

应用在设备端会再校验一次二进制 md5，并且先执行只读的 `target` / `selfcheck`，
自检不通过就不执行利用。

## 构建

需要 JDK 21、Android SDK 37.1、NDK 29.0.13113456、CMake 3.31.0、Gradle 9.9.3。

```sh
# 1) 准备固定版本的 Shizuku 源码
git submodule update --init --recursive
bash scripts/apply-shizuku-identity.sh
bash scripts/prepare-adb-pairing.sh

# 2) 编译
gradle --no-daemon --parallel :adbpairing:externalNativeBuildDebug :app:assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`。

> debug APK 约 80 MB：里面打包了完整的 Shizuku 服务端、内置 ADB 客户端、Compose 与
> Glasmio，而且 debug 构建不做 R8 与资源压缩。未使用的 SF Symbol 字体资产（75 MB）
> 已在打包阶段剔除。发布版走 R8 + 资源压缩后体积会低一个数量级。

CI 会额外复核：包名与版本号、应用名、`lib/arm64-v8a/libadb.so` 与 `libshizuku.so`
存在且只有 arm64-v8a、关键类在 dex 内、两个载荷的 md5 与上表一致。

> Shizuku 的嵌套 `api` 子模块在上游声明的是 SSH 地址。CI 与本地克隆都需要把
> `git@github.com:` 重写为 HTTPS：
> `git config --global url."https://github.com/".insteadOf "git@github.com:"`。

## 界面

导航完全交给框架自己的外壳：三个中文页签「获取 Root / 设备 / 设置」放在顶栏中央的
悬浮胶囊里，胶囊最前面是侧栏开关，点它会把整条顶栏形变成侧边的长菜单栏；顶栏左侧是
昼夜切换，右侧是三点按钮，展开为玻璃小菜单（分享诊断报告 / 检查 Root 通道 / 重启设备）。
页面标题由框架渲染，GsRoot 用 Playfair Display Black——1888 年伦敦气质的高对比 Didone
展示体，中文标题回落系统字体。

- **获取 Root**：一行状态（就绪 / 未就绪 / 执行中 / 已授权 / 未完成），一张分组列表
  （无线调试、配对码、无线配对、权限四项前置状态，或执行阶段，或结果事实），一个主按钮，
  一个次要入口（执行范围 / 实时日志）。执行中用一条细进度条表示链路进度。
- **设备**：硬件信息与诊断报告，可一键分享。
- **设置**：外观、关于、设备操作。

文案是工具口吻：只陈述状态，不做引导式说明；内置服务一律叫「无线配对」，界面里不出现
Shizuku 字样。

每一步的表单、Root 终端、日志与风险说明都在底部弹出的 sheet 里，主界面不堆叠。
内容落在系统背景上，只有悬浮控件是玻璃。

## 应用内流程

1. **身份门禁**：读取 `uname -r`、`ro.product.model`、`ro.product.device`、构建指纹、
   `id -u`；机型或内核不匹配立即停止。
2. **载荷部署**：把二进制、kernel profile、引导脚本推到 `/data/local/tmp`，分块 base64
   传输（按 76 字节折行，pty 行规程上限），设备端再校验 md5。
3. **profile 自检**：`timer_vivo19 … target` 与 `… selfcheck`（均为只读）。
4. **利用**：`timer_vivo19 --conf timer.conf --protocol 3 shell`，独占一条 ADB 流。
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
  去掉搜索与侧栏动作，玻璃背板、原生透镜与拖拽手感保持原样。
- [Shizuku](https://github.com/RikkaApps/Shizuku) — Apache-2.0，固定版本子模块。
- [Playfair Display](https://fonts.google.com/specimen/Playfair+Display) — OFL-1.1，字标字体。
- 上游 ADB pairing 客户端与 Shizuku starter 源码，Apache-2.0，随 `adbpairing/` 打包。
