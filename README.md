# Xiaomi eSIM LPA · Redmi K40

基于 [tehcneko/XiaomiEsimLPA](https://github.com/tehcneko/XiaomiEsimLPA)，适配 Redmi K40（alioth，MIUI 14 / Android 13）卡槽 2 的外置 eSIM，修复蜂窝服务开关和多行昵称显示。

从 [Releases](https://github.com/lmk26/XiaomiEsimLPA/releases/latest) 选择一个 ZIP，用 Magisk 安装，开启 Zygisk 后重启。

- **普通版** 在系统设置中管理 eSIM，不含远程应用。
- **Telegram 版** 额外支持私聊查看卡列表、启停和切换。请阅读[配置说明](remote/README.md)，操作时使用 Wi-Fi 或卡槽 1 联网。

两个版本共用模块 ID，安装会相互覆盖。卸载前请先启用卡槽 2，远程版还需停用并清除机器人配置。
