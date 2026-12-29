# Hyper5G Toggle & Timer

为澎湃 OS 控制中心的「移动数据」卡片添加 5G 开关和定时器。

本项目的代码都是向 AI Agent「许愿」实现的。

长按「移动数据」打开卡片，就能一键开关双卡 5G，也可以临时开启或关闭 5G，到点自动恢复。适合需要在 4G 和 5G 之间临时切换、又怕忘记切回来的人，尤其适合对功耗比较敏感的老手机。

模块基于 Zygisk，无需安装 LSPosed。通过 Root 管理器刷入后，重启手机即可使用。

[Releases 下载](https://github.com/YaoRuy/Hyper5G-Toggle-Timer/releases) · [代码来源](NOTICE.md)

支持澎湃 OS 的**高级材质**和普通模糊。按钮和滑条会自动适配分辨率，也可以在支持 WebUI 的 Root 管理器中手动调节大小。

## 安装方法

1. 确认已安装并启用 Zygisk 或兼容实现（如 Zygisk Next）。模块需要 ARM64、Android 13 或更高版本，以及 Zygisk API 4 支持。
2. 在 [Releases](https://github.com/YaoRuy/Hyper5G-Toggle-Timer/releases) 的 **Assets** 中下载模块 ZIP，注意不要下载 Source code。升级前请先结束正在运行的倒计时。
3. 通过 Root 管理器刷入模块并重启。解锁后长按「移动数据」查看开关。若首次重启后没有显示，可再重启一次。

**仅在小米 11 Ultra 上实测**，测试环境为澎湃 OS 2（Android 14）、简体中文控制中心、APatch + Zygisk Next。

## 操作

| 操作 | 结果 |
| --- | --- |
| 点按 5G | 蓝色表示至少一张卡已开启 5G，此时点按会统一关闭。两张卡都关闭时，点按会统一开启 |
| 拖到 30 分钟、1 小时、2 小时或 8 小时 | 松手时立即切换并开始倒计时，到点恢复每张卡原来的设置 |
| 倒计时中再次拖动 | 只调整时长 |
| 拉回最左端或在倒计时中点按 5G | 提前恢复每张卡原来的设置 |

### 定时切换

以 30 分钟为例，松手时立即切换 5G 开关并开始计时。

| 计时前 | 松手后 | 30 分钟后 |
| --- | --- | --- |
| 5G 已开启 | 关闭 5G | 恢复开启 |
| 5G 已关闭 | 开启 5G | 恢复关闭 |

**双卡状态保持**　计时器会分别记录两张卡的 5G 开关状态。例如，卡 1 已开启 5G，卡 2 已关闭 5G。启动 30 分钟定时后，卡 1 临时关闭 5G，到点自动恢复开启。卡 2 的 5G 开关始终保持关闭。

模块只调整 5G 开关，不锁定网络制式，也不更改默认上网卡。

**注意**　深度休眠可能推迟恢复。重启手机或 SystemUI 会清除倒计时，临时设置可能保留。换卡、系统权限不足或从其他入口修改设置后，请手动核对两张卡的状态。

## 尺寸调节

默认根据控制中心「更多设置」按钮的实际宽高，计算 5G 按钮、滑条、文字的大小和间距。

如果 Root 管理器支持 KernelSU WebUI 接口，可以从模块页打开 WebUI，预览并调整按钮大小、左右边距、下方留白、按钮间隔和字号。保存后重新打开「移动数据」卡片即可生效。普通浏览器仅支持预览。

设置保存在当前用户的 Secure 设置项 `nr_timer_star_layout` 中。卸载前建议点击「恢复默认」并保存，以清除设置。页面离线运行，不启动 HTTP 服务。

## 反馈与构建

反馈时请附上机型、系统完整版本、Android 版本、分辨率、高级材质开关状态和复现步骤。截图请遮住手机号、余额和通知内容。如需提供日志，请只附上筛选后的 `NrTimer` 日志。

构建环境与依赖见[源码构建](INSTALL.md#源码构建)。

## 致谢

- [HyperCeiler（西米露）](https://github.com/ReChronoRain/HyperCeiler) — 小米 5G 接口、控制中心面板识别和高级材质的实现参考。
- [topjohnwu](https://github.com/topjohnwu/zygisk-module-sample) — Zygisk API 及示例。
- [MIUIX 社区](https://github.com/miuix-kotlin-multiplatform/miuix) — 平滑圆角绘制资料。

## 开源协议

本项目采用 [GNU Affero General Public License v3.0](LICENSE)（AGPL-3.0-only）。第三方代码来源及许可声明见 [NOTICE.md](NOTICE.md)。
