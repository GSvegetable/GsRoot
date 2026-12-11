# GsRoot

iQOO Pad 2（iPA2453 / DPD2345）临时 Root 工具的 Android 应用。

目标：让拿到设备的人用最少的步骤跑通 V19.1 利用链。

口径：临时 uid=0 root，重启后失效；完整 capability、KernelSU 集成、重启持久化都不在范围内。

## 目录

| 路径 | 说明 |
|---|---|
| `app/src/main/java/com/gongshui/timerrootassistant/MainActivity.kt` | 主界面（Compose） |
| `app/src/main/java/com/gongshui/timerrootassistant/glassmenu/` | 玻璃菜单绘制 |
| `design/prototype.html` | 界面重构原型，单文件，双击打开 |

## 状态

- 本仓库目前只包含从 vivo-iqoo 迁出的 2 个源文件，**不是完整工程**：`adb/`、`root/`、`glassmenu/` 的其余类，以及 Gradle / Manifest 构建配置尚未迁入。
- `design/prototype.html` 是新的界面方向原型（液态玻璃舞台），尚未落到 Compose。

## 来源

原位于 `GSvegetable/vivo-iqoo` 的 `TimerRootAssistant/` 目录，2026-12-12 迁出。
