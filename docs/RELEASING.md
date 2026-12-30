# 发布到 GitHub

这份文档记录把 ShotBox 上传到 GitHub 并发布 v1.3.0 的步骤。

## 1. 创建仓库

在 GitHub 上创建空仓库（不要勾选初始化 README / .gitignore），例如 `shotbox-android`。仓库名、可见性和许可证由维护者决定。

## 2. 推送代码与标签

```bash
git remote add origin git@github.com:<你的用户名>/shotbox-android.git
git push -u origin main
git push origin v1.3.0
```

建议在首次推送前把仓库本地提交身份换成自己的 GitHub 身份：

```bash
git config user.name "<你的名字>"
git config user.email "<你的 GitHub 邮箱或 noreply 邮箱>"
```

## 3. 上传 Release 附件

在 GitHub 的 **Releases → Draft a new release**：

- Tag：`v1.3.0`
- Title：`ShotBox v1.3.0`
- Description：复制 `docs/RELEASE_NOTES_v1.3.0.md`
- Assets：
  - `ShotBox-v1.3.0-debug.apk`
  - `ShotBox-src-v1.3.0.zip`
  - `SHA256SUMS.txt`

APK 是 debug 签名，只用于试用和内部验收，不要上传到应用商店。

## 4. 发布后检查

- README 的截图、文档链接、Release 链接显示正常
- Actions 的 `Android CI` 能完成 `assembleDebug` 与业务单测
- Release 附件 sha256 与 `BUILD_INFO.txt` 一致
- 确认已添加 `LICENSE`（如果需要开源）

## 5. 许可证

仓库使用 **Apache License 2.0**，`LICENSE` 文件由 GitHub 创建仓库时生成。若将来更换协议，需要同步更新 `LICENSE`、README 与 Release 说明。
