# Telegram 远程管理

仅适配 Redmi K40（alioth）、MIUI 14、Android 13、卡槽 2 外置 eUICC。远程版与原模块 ID 相同，会覆盖旧版本。先保留旧包，首次测试时请留在手机旁。已验证开机自启及重连，长期后台运行取决于系统策略。

## 配置

1. 用 Magisk 刷入 XiaomiEsimLPA-v5-telegram.zip，开启 Zygisk 后重启。单独安装 APK 无法获得系统权限。
2. 在 Telegram 官方 [@BotFather](https://t.me/BotFather) 发送 /newbot，为这台手机创建专用机器人。请勿复用其他程序或 Webhook 正在使用的机器人。
3. 在手机桌面打开「eSIM 远程管理」，填写自己 Telegram 账号的数字用户 ID（不是手机号、用户名或机器人 ID）和 Token。核对 ID 后启用并允许电话、通知权限。可通过 Telegram Desktop 导出本人账号 JSON 数据，查看 personal_information.user_id。
4. 手机需要能访问 api.telegram.org。查看通知栏状态，私聊机器人发送 /start 或 /status。先核对卡槽状态和配置名称，再试操作。若 MIUI 限制后台运行，请允许自启动并将电池策略设为无限制。重启后首次解锁才能读取配置。

## 行为与限制

- 首页按实际状态显示启用或停用，并提供获取列表、切换和刷新。获取列表只读，切换页只显示其他可选配置。确认切换前可以返回选卡页。导航会编辑原消息，发送 /status 可以重新打开首页。
- 应用在收到开机完成或应用更新广播时尝试恢复已配置的服务。MIUI 可能阻止自启动，系统休眠也可能延迟联网。重启后请先解锁并检查通知栏。
- Telegram 菜单和确认消息会显示完整电话号码，优先读取系统号码，其次使用昵称末尾 t: 标记的号码。缺少号码时只显示订阅 ID 和名称。号码随消息保存在 Telegram 云端，旧消息不会自动更新。

- 使用 [Telegram Bot API 长轮询](https://core.telegram.org/bots/api#getupdates)，无需开放端口。仅处理指定用户本人的私聊。卡名和操作结果会进入 Telegram 云端聊天，请避免在卡名里保存敏感信息。建议为账号开启两步验证。
- 只列出系统订阅数据库中与当前卡匹配的配置。# 后是系统订阅 ID。停用只关闭蜂窝服务，不删除配置。先启用卡槽才能切换。系统未同步的配置无法远程选择。
- 最新菜单有效 3 分钟，确认按钮 30 秒内一次有效。刷新会取消待确认操作。变更前重新读取卡状态，要求无通话、未开启飞行模式，并通过系统验证的 Wi-Fi 或卡槽 1 联网。部分 VPN 无法识别底层网络，可能拒绝变更。
- 切卡调用 [EuiccManager](https://developer.android.com/reference/android/telephony/euicc/EuiccManager)，回调成功后再检查实际订阅。系统要求交互时需在手机上处理。超时、掉线或未收到结果时，先用 /status 或手机设置核对，不保证自动回滚。已发给系统的操作无法撤销。
- Token 和 ID 保存在应用私有偏好中，未单独加密，具有 root 权限的程序可能读取。点击「停用并清除配置」可停止轮询。卸载前先清除配置、恢复卡槽服务，再移除模块。若 Token 泄露，请在 BotFather 撤销。

## 构建和测试

开发期间固定使用 `version.properties` 中的版本，重复构建覆盖同名产物。仅在计划发布时调整版本。

在 Android Studio 中打开 `remote/`，保留仓库相对路径。应用源码、资源和 JUnit 测试分别位于 `app/src/main/java`、`app/src/main/res` 和 `app/src/test/java`。两个构建共用的卡槽、昵称代码位于 `../zygisk/shared/`。使用 JDK 17、Android SDK Platform 34、Build Tools 36.0.0 及仓库中的 Gradle Wrapper。SDK 位置可在 Android Studio 中设置。

首次生成本地签名并打包远程版时，从仓库根目录执行以下命令。已有用户应先恢复原来的 `remote/signing/remote.p12` 和 `remote/signing/password`，必须保持证书一致。请勿提交或分发这两个文件。

```powershell
python remote/build.py --sdk D:\Program\Android\SDK
```

Python 入口负责首次创建签名、调用 Gradle 和校验 ZIP。已有签名后可以直接在 `remote/` 运行以下命令。

```powershell
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleRelease
.\gradlew.bat packageRemoteModule
```

- 签名 APK 输出到 `remote/app/build/outputs/apk/release/app-release.apk`。首次安装依赖系统特权，后续可用同签名的 release APK 覆盖更新。
- 远程版任务自动构建 APK，复用 `module/` 中的 Zygisk 库，加入 `remote/magisk/` 的安装脚本和权限 XML，生成仓库根目录下的 `XiaomiEsimLPA-v5-telegram.zip`。APK 在 ZIP 内为 `system/product/priv-app/EsimRemote/EsimRemote.apk`。不会把源码、签名私钥或 Gradle 缓存打进模块。
- 普通版继续用 `python zygisk/build.py`，只打包 `module/`，不包含远程应用。若修改共享代码，先执行 `python zygisk/build.py --library-only --sdk <SDK路径> --ndk <NDK路径>`，再构建远程版。Zygisk 构建需要 SDK 34、Build Tools 35.0.0 和 NDK r27c。
