# Pomodoro Kotlin | 番茄钟原生 Kotlin 版

[English](#english) | [中文](#中文)

---

## English

This directory is a native Android Kotlin migration copy of the original Vue/Vite PWA.

### Directory Boundary

This folder is the standalone native Android project. The original PWA stays in the parent repository root with `src/`, `public/`, `package.json`, and Vite config files.

- Work on the PWA from `D:\Project\pomodoro-pwa`.
- Work on the Kotlin Android version from `D:\Project\pomodoro-pwa\android-kotlin`.
- Android Studio should open this folder directly, not the PWA root.

### Migration Coverage

- **Jetpack Compose** replaces Vue screens.
- **Room** replaces IndexedDB/Dexie.
- **DataStore** replaces `localStorage`.
- **Foreground service + Android notifications** replace the notification service worker.
- **`kotlinx.serialization`** keeps JSON import/export compatible with the PWA backup shape.
- **OkHttp** provides the WebDAV sync path.
- **Android intents** replace the LifeUp URL launcher.
- **Material 3** light/dark color schemes mirror the PWA CSS variables.

### Open In Android Studio

Open this folder as a Gradle project:
`D:\Project\pomodoro-pwa\android-kotlin`

Then sync Gradle and run the `app` configuration.

### Implemented Native Modules

- `data/db`: Room entities, DAO, and database for categories and timer records.
- `data/backup`: PWA-compatible JSON import/export and CSV export helpers.
- `data/preferences`: DataStore-backed timer/session/sync/LifeUp/WebDAV preferences.
- `service`: Foreground timer service and persistent notification actions.
- `ui/screens`: Compose screens for timer, stats, categories, and data sync.
- `data/sync`: WebDAV upload/download overwrite, smart merge, and WorkManager worker.
- `data/LifeUpIntegration.kt`: native `Intent.ACTION_VIEW` bridge for `lifeup://api/add_pomodoro`.

### PWA Parity Notes

- **Timer**: Supports count-up, countdown, pause/resume, 24-hour restore guard, midnight splitting, auto-save on countdown finish, and LifeUp handoff.
- **Categories**: Keeps PWA default names/colors, parent/child structure, archive state, and delete-with-records behavior.
- **Stats**: Supports day/week/month/custom ranges, blocks navigation into future periods, shows chart summaries, lists records, and can delete a single record.
- **Data Sync**: Preserves PWA WebDAV file name `pomodoro-backup.json`; uploads use PWA-style raw IndexedDB field names (`created_at`, integer `archived`).
- **JSON Import**: Accepts both camelCase and legacy snake_case fields, plus `archived` as either boolean or `0`/`1`.

### Build

```powershell
gradle :app:assembleDebug
```

---

## 中文

本目录是从原始 Vue/Vite PWA 迁移而来的原生 Android Kotlin 版本。

### 目录边界

本文件夹是一个独立的原生 Android 项目。原始 PWA 项目保留在父级仓库根目录下（包含 `src/`, `public/`, `package.json` 和 Vite 配置文件）。

- PWA 开发路径：`D:\Project\pomodoro-pwa`
- Kotlin Android 开发路径：`D:\Project\pomodoro-pwa\android-kotlin`
- Android Studio 应直接打开此文件夹，而不是 PWA 根目录。

### 迁移内容

- **Jetpack Compose** 替代 Vue 界面。
- **Room** 替代 IndexedDB/Dexie。
- **DataStore** 替代 `localStorage`。
- **前台服务 + Android 通知** 替代通知 Service Worker。
- **`kotlinx.serialization`** 保持 JSON 导入/导出与 PWA 备份格式兼容。
- **OkHttp** 提供 WebDAV 同步路径。
- **Android Intents** 替代 LifeUp URL 启动器。
- **Material 3** 亮/暗色调映射 PWA 的 CSS 变量。

### 在 Android Studio 中打开

将此文件夹作为 Gradle 项目打开：
`D:\Project\pomodoro-pwa\android-kotlin`

然后同步 Gradle 并运行 `app` 配置。

### 已实现的原生模块

- `data/db`: 用于分类和计时记录的 Room 实体、DAO 和数据库。
- `data/backup`: 兼容 PWA 的 JSON 导入/导出和 CSV 导出助手。
- `data/preferences`: 基于 DataStore 的计时/会话/同步/LifeUp/WebDAV 偏好设置。
- `service`: 前台计时器服务和持久通知操作。
- `ui/screens`: 计时器、统计、分类和数据同步的 Compose 界面。
- `data/sync`: WebDAV 上传/下载覆盖、智能合并和 WorkManager 后台任务。
- `data/LifeUpIntegration.kt`: `lifeup://api/add_pomodoro` 的原生 `Intent.ACTION_VIEW` 桥接。

### PWA 功能对等说明

- **计时器**: 支持正向计时、倒计时、暂停/恢复、24 小时恢复保护、跨午夜分割、倒计时结束自动保存以及 LifeUp 联动。
- **分类**: 保留 PWA 默认名称/颜色、父子结构、归档状态以及联动删除行为。
- **统计**: 支持日/周/月/自定义范围，禁止导航至未来时段，显示图表摘要，列出记录并支持删除单条记录。
- **数据同步**: 保留 PWA WebDAV 文件名 `pomodoro-backup.json`；上传使用 PWA 风格的原始 IndexedDB 字段名（如 `created_at` 和整数型的 `archived`）。
- **JSON 导入**: 同时兼容 camelCase 和旧版 snake_case 字段，且 `archived` 字段支持布尔值或 `0`/`1`。

### 构建

```powershell
gradle :app:assembleDebug
```
