# Smooth Motion Player

> 24/30fps 番剧实时补帧到 60fps 的安卓本地播放器。
>
> **代码主体来自 [Ivorisnoob/smoothmotion-android](https://github.com/Ivorisnoob/smoothmotion-android)（Apache-2.0）**，插帧引擎、Media3 集成层与文档均为上游原样保留；本仓库新增的是 `app/` 模块——一个完整的播放器 App。
>
> 详细归属与署名见文末「[目录结构与代码来源](#目录结构与代码来源)」与「[致谢与许可](#致谢与许可)」。

---

## 为什么做这个

大部分日本 TV 动画、国产番剧几乎是 **24 帧**制作的。这个帧率在当年的 CRT 电视上没问题，但放到今天 60Hz / 90Hz 的手机屏幕上，问题就很明显：

- 横向摇镜（pan）时整幅画面像在抖，背景线条一道道割裂
- 镜头缓慢推进时，人脸、纹理持续轻微颤动
- 片头曲的高速运镜顿挫感明显到出戏
- 字幕横向滚动一顿一顿地跳

动画比实拍更吃亏：平涂色块 + 清晰黑边线条，一旦抖动，线条边缘的闪烁比实拍画面刺眼得多。**同一段 24fps 素材，动画看起来比电影更不流畅。**

这个 App 的目标很单一：**让老番在现在的屏幕上，还原它本该有的顺滑。**

---

## 它怎么做到的

不转码、不改文件、不多占一个字节。

解码器照常吐出 24 帧，GPU 在相邻两帧之间实时算出中间帧，输出端稳定给出 60 帧。全程在播放时进行，拖进度条、暂停、切集都不受影响，开关即时生效。

引擎走 OpenGL ES 3.2 compute shader，**不依赖 Vulkan，也不要求 Android 13**。设备需支持 ES 3.2，可用 `SmoothMotion.isSupported(context)` 检测；Adreno 640 上 1080p→60 可行，4K 会因超过 2.2MP 自动降档。

---

## 功能

| | 功能 | 说明 |
|---|---|---|
| 🎞 | 实时补帧 | 24/30 → 60fps，上限可选 60 / 90 / 120；60Hz 屏选 120 会锁在 60（状态行显示 held below 120 by the screen），大分辨率会自动降档 |
| 💬 | 字幕 | 外挂 SRT / ASS / VTT / TTML，或切换内嵌字幕轨 |
| 🎧 | 多音轨 | 读取片源内所有音轨，随时切换 |
| ⏩ | 倍速 | 0.5x – 3.0x，倍速下可工作，但 0.5x 等低速时源帧率可能低于引擎测量下限（约 17fps），状态会停在 Measuring the video，补帧不启动 —— 待真机确认 |
| 👆 | 长按加速 | B 站式长按画面 0.5 秒切 2x，带振动与动态倍速胶囊，松手 0.1 秒淡出 |
| 🔁 | 播放模式 | 单集循环 / 自动下一集 / 随机 |
| 📂 | 文件夹播放列表 | 自动把同目录下的视频组成播放列表 |
| 🖼 | 画面比例 | 适应 / 裁剪 / 拉伸 / 固定宽高，记忆设置 |
| 📱 | 屏幕方向 | 感应 / 强制横屏 / 强制竖屏，横屏真全屏 |
| 🔒 | 屏幕锁定 | 一键锁定防误触，锁图标居中双显 |
| 🎛 | 工具栏排序 | 设置内调整 9 个功能按钮顺序，重启保持 |

---

## 构建

需要 JDK 21 与 Android SDK 36。

```bash
./gradlew :app:assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`

也可以直接使用仓库内的 GitHub Actions（`.github/workflows/build.yml`），推送即构建并上传 APK 产物。

---

## 安装

**[⬇️ 下载最新版 APK](https://github.com/hkym1677/smoothmotion-player/releases/latest)**

调试签名构建，需在开发者选项中允许安装未知来源应用。

1. 从上方链接下载 `SmoothMotionPlayer-v0.1.0.apk`（Release 页面匿名可下，无需 GitHub 账号）
2. 若已装旧版，**先卸载**再装（不同构建的调试签名不同；`v0.1.0` 起包名为 `io.github.hkym1677.smoothmotion.player`）
3. 打开 → 点「选视频」选择本地文件
4. 状态行出现 `补帧：24 → 60 fps` 即表示生效

> 不想用 Release？也可以进 **Actions → 最新一次 `build` → Artifacts → `smooth-motion-player-debug`** 下载，但该方式需要登录 GitHub。

---

## 已知局限

- **HDR 片源不插帧**（上游引擎限制），自动回退普通播放
- 输出帧率 = min(用户设的上限, 屏幕当前刷新率)：60Hz 屏最高 60fps，未提供 48 档。大分辨率（>2.2MP）会自动 120 → 90 → 60 降档
- 片源帧率接近屏幕刷新率时直接透传：60Hz 屏上 60fps 片源不补；120Hz 屏上 60fps 会被补到 120
- 亮度 / 音量 / 快进滑动手势尚未实现

---

## 目录结构与代码来源

本仓库**不是从零实现的插帧引擎**。代码主体来自上游，仅 `app/` 模块为本仓库新增。请以下表理解各部分的归属：

| 路径 | 说明 | 来源 |
|---|---|---|
| `app/` | 播放器 App：界面、字幕、音轨、播放模式、播放列表、锁屏、长按加速、工具栏排序 | **本仓库新增** |
| `smoothmotion-core/` | 插帧引擎核心 `ComputeMotionEngine.kt` 等 | 上游 Ivorisnoob/smoothmotion-android |
| `smoothmotion-media3/` | Media3 / ExoPlayer 集成层 | 上游 Ivorisnoob/smoothmotion-android |
| `smoothmotion-ui/` | PlayerView 绑定工具 | 上游 Ivorisnoob/smoothmotion-android |
| `sample/` | 上游示例 App，未改动，用作回归基线 | 上游 Ivorisnoob/smoothmotion-android |
| `docs/` | 集成文档与运行时陷阱说明 | 上游 Ivorisnoob/smoothmotion-android |
| `LICENSE` / `NOTICE` | Apache-2.0 许可证与版权声明 | 上游，原样保留 |

---

## 致谢与许可

### 插帧引擎

- [Ivorisnoob/smoothmotion-android](https://github.com/Ivorisnoob/smoothmotion-android)，作者 **Ivorisnoob**，Apache License 2.0。
- 本仓库的插帧引擎、Media3 集成层、`docs/` 与 `sample/` 均直接来自该项目，未修改其算法实现。
- 本仓库的增量工作集中在 `app/` 模块：完整的播放器界面、字幕（外挂 + 内嵌轨）、多音轨、倍速、B 站式长按加速、播放模式、文件夹播放列表、画面比例、屏幕方向、屏幕锁定、工具栏排序。

### 帧渲染器（间接来自 open-svpflow）

`smoothmotion-core` 中的 **帧渲染器、覆盖与坏区遮罩、场景分类、相位重定时** 这部分代码
（位于 `ComputeMotionEngine.kt`）来自 [Z1xus/open-svpflow](https://github.com/Z1xus/open-svpflow)
（commit `a334f02`），Apache License 2.0。

open-svpflow 是 [SmoothVideo Project (SVP)](https://www.svp-team.com/) 的 VapourSynth 插件 **SVPFlow**
的独立重实现，**不含 SVP 本体代码**。

因此，本项目间接包含 open-svpflow 的代码，一并遵守 Apache License 2.0 的署名要求。

### 许可

- 本项目沿用上游 **Apache License 2.0**，全文见 [LICENSE](LICENSE)。
- 原始版权声明见 [NOTICE](NOTICE) 与 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)，均原样保留。
- 如需再分发，请同时保留上述文件与本节署名。

上游文档（集成顺序、运行时陷阱）请直接看 [`docs/INTEGRATION.md`](docs/INTEGRATION.md) 与 [`docs/TRAPS.md`](docs/TRAPS.md)，那里的约束同样适用本仓库。