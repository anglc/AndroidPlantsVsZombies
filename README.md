# PlantsVsZombies（Android Kotlin 改写）

基于 [marblexu/PythonPlantsVsZombies](https://github.com/marblexu/PythonPlantsVsZombies) 的个人学习向改写。  
Kotlin 原生 Android 客户端，支持手机与平板横屏触控。

**仅供个人学习与非商业使用。** 素材来源于原 Python 项目；植物大战僵尸相关 IP 归 PopCap/EA。本仓库不含广告、内购与联网强制依赖。

## 目录

| 路径 | 说明 |
|------|------|
| `android/` | Kotlin 原生 Android 工程（主交付） |
| `desktop-python/` | 原 Python/Pygame 参考实现 |

## 功能（对齐原 fork）

- 主菜单 → 冒险模式
- 选卡面板 / 传送带选卡 / 坚果保龄球
- 白天 / 夜晚背景与关卡 JSON（`level_1`–`level_5`）
- 植物：向日葵、豌豆、寒冰豌、坚果、樱桃、三线、双发、大嘴花、蘑菇类、地刺、倭瓜、辣椒等
- 僵尸：普通、路障、铁桶、旗帜、读报
- 阳光、割草机、胜负结算
- 设计分辨率 800×600，letterbox 适配手机/平板

## 下载 APK（GitHub Releases）

- 持续更新（`android-kotlin` 自动构建）：https://github.com/anglc/AndroidPlantsVsZombies/releases/tag/latest-debug  
- 直接下载最新包：https://github.com/anglc/AndroidPlantsVsZombies/releases/download/latest-debug/PlantsVsZombies-debug.apk  
- 版本标签发行版：https://github.com/anglc/AndroidPlantsVsZombies/releases  

推送到 `android-kotlin` 或打 `v*` 标签会触发 [GitHub Actions](https://github.com/anglc/AndroidPlantsVsZombies/actions) 自动编译并上传 APK。也可在 Actions 页手动 **Run workflow**。

## 本地构建 APK

环境：JDK 17+、Android SDK（API 34）

```bash
cd android
# 如需，编辑 local.properties 中的 sdk.dir
./gradlew :app:assembleDebug
```

产物：`android/app/build/outputs/apk/debug/app-debug.apk`

安装到设备（需开启「未知来源」）：

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## 游玩提示（家长）

- 横屏游玩；点「冒险」进入，选最多 8 张植物卡后点开始
- 点卡片再点草地格子种植；点阳光收集
- 建议用系统「数字健康 / 应用计时」限制游玩时长

## 桌面参考版

```bash
cd desktop-python
python main.py   # 需 Python3 + pygame
```
