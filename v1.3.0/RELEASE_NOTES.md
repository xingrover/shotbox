# ShotBox v1.3.0

分镜盒子 ShotBox 是一个离线优先的 Android 分镜辅助工具：用中文剧组术语完成「项目 → 场次 → 镜头 → 拍摄清单 → 分镜表 PDF」的流程。

## 本次更新

### 所有项目都能自定义封面

- 项目卡菜单、项目详情菜单新增「更换封面」
- 5 个预设封面配色 + 自定义 HEX 色（`#RRGGBB`）
- 从相册选择封面图、移除图片、恢复默认
- 封面固定按 16:9 CenterCrop 显示

### 画幅仅记录，不改变封面

- 项目详情顶部为固定 16:9 封面，不再随画幅变化
- 16:9 / 2.39:1 / 4:3 / 9:16 只更新 `aspectRatio` 元数据
- 新建项目页同样使用固定 16:9 封面预览

### 数据与备份

- Room v1 → v2：`projects` 新增可空 `coverImageUri` 字段，旧项目自动回退程序化封面
- 备份 zip 的 manifest 新增 `coverImageUri`，封面图随 `images/` 一起导出/恢复

## 安装

1. 下载 `ShotBox-v1.3.0-debug.apk`
2. 允许「安装未知应用」后安装
3. 或使用 adb：

```bash
adb install -r ShotBox-v1.3.0-debug.apk
```

- 包名：`com.shotbox.app`
- 版本：1.3.0（versionCode 4）
- 支持：Android 8.0+（minSdk 26 / targetSdk 34）
- 签名：Android debug keystore（仅用于测试，不可上架）
- 许可证：Apache License 2.0

## 校验值

```
SHA-256  daaa5e9c7f3d943db1eb352ca3ca45834b7c253659d9d70fd9ad408212bc6b78
大小     11,624,332 bytes
```

## 已有功能

- 项目管理、场次 / 镜头 CRUD、长按拖拽排序、多画幅记录
- 镜头卡字段：景别、运镜、时长、焦段、设备、描述、台词、备注、状态、相册参考图
- 手绘分镜、故事板连看、现场全屏模式
- 拍摄清单、进度统计、状态筛选
- A4 横版 PDF 分镜表、长图、文本清单与系统分享
- 全部项目 zip 备份 / 合并恢复

## 已知限制

- debug 签名，仅用于试用与内部验收
- 构建机没有 Android 真机 / 模拟器；界面截图为 Robolectric 渲染，非真机截图
- Room v1 → v2 迁移尚未在真机上做覆盖升级验证
- 现场模式在 Robolectric 截图里画面区未渲染，需真机确认
- 仅深色主题；手绘为单层位图，无压感 / 图层

## 构建

```bash
./gradlew :app:assembleDebug
```

环境：JDK 17、Android SDK 34、Gradle 8.7（wrapper 已附带）。
