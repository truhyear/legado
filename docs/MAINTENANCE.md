# 维护手册（fork 版）

> 目标：把 `refgd/legado` fork 到你自己账号下，由我（助手）承担日常更新：依赖升级、崩溃修复、构建发布、上游同步、issue 处理。
> 本文件是操作手册 + 已经落地的脚手架说明。所有命令都在 Windows + PowerShell 下验证过（本机已实跑通构建链路）。

---

## 1. 仓库体检结论（截至 fork 时刻）

| 项目 | 事实 |
| --- | --- |
| 上游 | `https://github.com/refgd/legado`，默认分支 **`own`**（不是 main） |
| 派生链 | `refgd/legado` ← `rimvoid/legado` ←（源）`Luoyacheng/legado-E` ← `gedoor/legado` |
| 最后一次提交 | `accef33` 2026-06-21（"u"），距今约 5 个多月 → 停更 |
| 分支 | `own`（489 commits，最新）、`main` / `updev`（2026-05-16，另一条线）、`rust`（2026-05-24，实验：替换 Rhino/Cronet/Jsoup/OkHttp） |
| 发布 | 最近 tag `3.26.062203`（2026-06-21）；版本号规则 `3.<yy.MMddHH>`，`versionCode = 10000 + git commit 数` |
| 规模 | 1066 个 `.kt/.java`，约 18.7 万行；模块 `:app`、`:modules:book`、`:modules:rhino`（`modules/web` 未 include） |
| 技术栈 | AGP 8.13.2 / Kotlin 2.3.10 / KSP 2.3.7 / Gradle 8.14.4 / JDK 17 / compileSdk 36 / targetSdk 36 / minSdk 21 |
| 构建特性 | ViewBinding + KSP（Room、Glide）、`git rev-list` 计算 versionCode、Cronet jar 提交在 `app/cronetlib`、`assets/cronet.json` 用 MD5 校验运行时下载的 `libcronet.so` |
| 许可证 | GPL-3.0 → fork 后**必须继续开源**，改了要发源码；不能闭源分发 |
| 应用 ID | `io.legado.app`，release/beta 后缀 `.refgd`，debug 后缀 `.debug`（可与原版共存） |
| CI 现状 | 只有 `publish-release-to-telegram.yml`（发布后转发 TG），**没有构建流水线** → APK 一直是作者本机手工出的 |
| 待办 | 16 个 open issue |

结论：这个 fork 的短板不是代码，而是**没有可复现的构建与发布链路**。补上 CI + 版本策略，就能稳定接手。

### 已知的两个坑（本机实测）

1. **`maven.google.com` / `dl.google.com` 直连不通**（TLS 握手中断）。必须走镜像：
   - Maven：`https://maven.aliyun.com/repository/google`、`.../public`、`.../gradle-plugin`
   - Android SDK：`https://mirrors.cloud.tencent.com/AndroidSDK/`（用 `SDK_TEST_BASE_URL` 让 sdkmanager 走镜像）
   - `storage.googleapis.com` 可直连 → Cronet 下载不受影响
2. **新版 cmdline-tools 的 `sdkmanager` 已废弃**，会尝试从 `dl.google.com` 拉 `android-cli.exe` 并失败。用 classic 版：`commandlinetools-win-13114758_latest.zip`。

---

## 2. Fork 与仓库接线

```powershell
# 一次性：登录（token 权限 repo + workflow）
winget install --id GitHub.cli -e
gh auth login

# fork（不要 --clone，保持和上游同名）
gh repo fork refgd/legado --clone=false

# 本地仓库已经就绪：D:\DeepSeek\work\repos\legado（clone 自 refgd/legado，分支 own）
cd D:\DeepSeek\work\repos\legado

# 三远程布局
git remote rename origin upstream          # 上游 = refgd/legado
git remote add origin https://github.com/<你的账号>/legado.git
git remote -v

# 推送自有分支
git push -u origin own
git branch dev own
git push -u origin dev
```

分支模型（简单够用）：

| 分支 | 用途 | 规则 |
| --- | --- | --- |
| `own` | 稳定线，跟上游同构，所有 release 从这里打 tag | 只接受已验证的合并 |
| `dev` | 日常开发/依赖升级 | 我在这里提交，CI 跑通后合 `own` |
| `feature/*`、`fix/*` | 单点改动 | PR → `dev` |

版本与 tag：

```
versionName = 3.<yy.MMddHH>      例：3.26.120600（2026-12-06 00 时）
versionCode = 10000 + commit 数   （构建脚本自动算，不要手改）
tag         = 3.26.120600         （tag 名必须等于 versionName，release 流水线据此命名 APK）
```

打 tag 发布：

```powershell
git tag 3.26.120600
git push origin 3.26.120600       # 触发 release.yml → 出签名 APK 并建 GitHub Release
```

---

## 3. 本机构建（Windows，已跑通）

一次性环境（脚本：`scripts/build-local.ps1` 会自动检查）：

```powershell
winget install --id Git.Git -e
winget install --id Microsoft.OpenJDK.17 -e

# Android SDK：装到 D:\Android\Sdk（classic cmdline-tools + 腾讯镜像）
powershell -File D:\Android\setup-sdk2.ps1

# Gradle 镜像：把 aliyun-mirror.gradle 放进 $GRADLE_USER_HOME\init.d\
#   （本机已经放在 D:\Android\gradle-home\init.d\aliyun-mirror.gradle）

# local.properties（已被 .gitignore 忽略）
# sdk.dir=D\:\\Android\\Sdk
```

出包：

```powershell
$env:JAVA_HOME='C:\Program Files\Microsoft\jdk-17.0.21.103-hotspot'
$env:GRADLE_USER_HOME='D:\Android\gradle-home'
cd D:\DeepSeek\work\repos\legado
.\gradlew.bat :app:assembleDebug
# 产物：app\build\outputs\apk\app\debug\legado_app_<versionName>_<versionCode>.apk
```

签名 release（本机）：

```powershell
keytool -genkeypair -v -keystore keystore.jks -alias legado -keyalg RSA -keysize 2048 -validity 36500
.\gradlew.bat :app:assembleRelease `
  -PRELEASE_STORE_FILE=..\keystore.jks `
  -PRELEASE_STORE_PASSWORD=*** -PRELEASE_KEY_ALIAS=legado -PRELEASE_KEY_PASSWORD=***
```

> `keystore.jks` 绝不进仓库；本地放 `D:\Android\keystore\legado.jks`。

---

## 4. CI/CD（本次新增）

| 文件 | 触发 | 作用 |
| --- | --- | --- |
| `.github/workflows/build.yml` | push 到 `own`/`dev`、PR、手动 | JDK17 + SDK36 + Gradle 缓存 → `assembleDebug` + `lint` → 上传 APK 与报告 |
| `.github/workflows/release.yml` | push tag `3.*`、手动 | 解码 keystore → `assembleRelease` → 建 Release 上传 APK（复用现有 TG 转发流水线） |

必需的仓库 secret：

| Secret | 说明 |
| --- | --- |
| `KEYSTORE_BASE64` | `[Convert]::ToBase64String([IO.File]::ReadAllBytes('keystore.jks'))` |
| `KEYSTORE_PASSWORD` | keystore 口令 |
| `KEY_ALIAS` / `KEY_PASSWORD` | 签名 alias 与口令 |
| `TELEGRAM_BOT_TOKEN` / `TELEGRAM_CHAT_ID` | 已有，发布转发用（可留空则跳过） |

```powershell
# 生成 base64 并写入 secret
$b64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes('D:\Android\keystore\legado.jks'))
$b64 | gh secret set KEYSTORE_BASE64
gh secret set KEYSTORE_PASSWORD
gh secret set KEY_ALIAS
gh secret set KEY_PASSWORD
```

---

## 4.5 CI 踩坑记录（都是实跑踩出来的，改工作流前先看）

| 坑 | 现象 | 结论 |
| --- | --- | --- |
| `android-actions/setup-android@v3` | 20 秒内必失败 | 该 action 执行 `sdkmanager tools`，新版 SDK 已移除该包 → **不要用**，直接用 runner 自带的 `/usr/local/lib/android/sdk/cmdline-tools/latest/bin/sdkmanager` |
| 阿里云镜像放 CI | `502 Bad Gateway` 拉 KSP 插件 marker，插件解析直接失败 | 阿里云对 GitHub 海外出口 IP 不稳定 → **CI 用官方仓库**，镜像只留本机（本机 `maven.google.com` 不通才需要） |
| Maven Central 429 | `Received status code 429` 拉 splitties AAR | CI 出口 IP 被限流 → 构建步骤加 **失败自动重试一次** |
| `actions/setup-java` 的 `cache: gradle` | 插件 marker 报 not found，且每次换一个包报错 | 失败运行的负面元数据缓存被同 key 复用 → release 工作流 **关闭 gradle cache** |
| keystore 路径 | `Keystore file '.../app/signing/keystore.jks' not found` | `storeFile file(...)` 以 `app/` 为基准 → 传 **绝对路径** `${{ github.workspace }}/signing/keystore.jks` |
| `find ... \| head -n1` 取 APK | `FileNotFoundException: `（路径为空） | Actions 默认 `bash -eo pipefail`，SIGPIPE 让变量为空 → 用 `find -print -quit`，并先 `cp` 到 `dist/` |

签发的 APK 校验（已实测）：

```
Signer #1 certificate DN: CN=legado fork, OU=truhyear, O=legado, L=CN, ST=CN, C=CN
SHA-256: 67da2d643e2d555f1cc8cad202341953649b32847151df22d6648760f232f89d
package: io.legado.app.refgd  versionCode 10499  versionName 3.26.120600
```

> versionCode 会随提交数增长（`10000 + commits`），所以同一个 tag 在不同提交上重跑会得到不同 versionCode —— 发版前先确认 tag 指向的提交。

---

## 5. 上游同步（关键：没有共同祖先）

`refgd/legado` 与源仓库 `Luoyacheng/legado-E` 的历史**不留共同祖先**（实测 `git merge-base` 不可用，GitHub compare 直接报 no common ancestor）。所以：

- 不要指望 `git merge upstream/main`；
- `refgd/legado:own` 就是我们的"上游"，日常 `git pull upstream own` 即可；
- 想吸收源仓库/其它 fork 的改动 → **按 commit 打补丁**：`scripts/sync-upstream.ps1` 逐条 `git apply -3`，冲突留给人看。

```powershell
# 查看上游 own 有、我们没有的提交
git fetch upstream --tags
git log --oneline --no-merges HEAD..upstream/own

# 选择性吸收某个提交
git cherry-pick <sha>          # 同一历史线时
# 不同历史线（源仓库）：
git -C ..\legado-E format-patch -1 <sha> --stdout | git apply -3
```

---

## 6. 固定维护节奏（我执行）

| 周期 | 动作 |
| --- | --- |
| 每周 | 拉上游 → 冲突处理 → 跑 CI；清 issue（打 `bug`/`enhancement`/`need-info`）；看崩溃日志 |
| 每月 | 依赖升级 PR（`gradle/libs.versions.toml`）：AGP / Kotlin / KSP 同步升；`libs.versions.toml` 里标了"不要更新版本"的（hutool、protobuf-javalite、jsoup、commons-text、rhino）**保持不动**，注释里写了原因 |
| 每季度 | `targetSdk` 评估（Google Play 每年要求递增；36 已是最新）、Cronet 版本升级（改 `gradle.properties` 的 `CronetVersion` 后必须跑 `gradlew app:downloadCronet` 重新生成 `assets/cronet.json` 的 MD5，否则运行时下载校验失败） |
| 发版前 | 回归清单：书源导入/搜索/换源、本地 TXT/EPUB 打开、朗读 TTS、听书后台、WebDAV 备份恢复、阅读进度同步、主题切换、Android 7/10/14/16 各一台真机冒烟 |

依赖升级的验证门槛（我会照此判定）：CI 绿 + 至少 1 台真机冒烟 + 无新增 `lint` error + APK 体积变化 < 5%。

---

## 7. 我要做的第一批事（建议顺序）

1. 用 CI 出一版 `3.26.120600` 基线 APK，确认"当前代码可复现构建"（本机已能出包，见第 3 节）。
2. 修 16 个 open issue 中可复现的崩溃（优先 `java.lang.*Exception` 类，附堆栈）。
3. 依赖面板体检：`gradlew :app:dependencies` → 找出已有安全公告的库（okhttp 5.3.2、glide 5.0.5、jsoup 1.16.2 已知 CVE 的评估）。
4. 上一版 GitHub Actions 自动构建 + 自动 Release（本文件第 4 节已完成配置，等 secret 配好即可跑）。
5. 加 `detekt`/`lint` 基线？先不引入，避免 18 万行代码一次性爆红。

---

## 8. 合规红线（fork 必须遵守）

- GPL-3.0：分发 APK 必须同时提供对应源码（本仓库公开即满足）；修改处标注来源。
- 上游 `LEGAL`/免责声明与 GPL 头必须保留；不得移除原作者版权声明。
- 应用名/包名可以改（`applicationIdSuffix` 已隔离），但不要用原作者的发布渠道冒充官方。
