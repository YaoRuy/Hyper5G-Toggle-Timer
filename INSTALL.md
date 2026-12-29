# Hyper5G Toggle & Timer 0.3.2-beta.1 · 小米 11 Ultra / 澎湃 OS 2 简体中文

0.3.2-beta.1 仅通过编译和模拟测试，尚未在手机上验证。需要 ARM64、Android 13 或更高版本和 Zygisk API 4 兼容环境。不用 LSPosed。升级前请结束旧版倒计时并记录两张卡的原始偏好。

## 升级和回退

在模块管理器从本地安装 Hyper5G-Timer-v0.3.2-beta.1.zip，模块 ID 沿用 nr_timer_star，覆盖后重启。不要刷入 source 包。先确认已经有可用的救援方式。SystemUI 模块异常可能导致状态栏或系统界面反复重启。退回旧版可覆盖安装之前的 Hyper5G-Timer-v0.3.1.zip 并重启，也可以停用本模块重启。界面不可用时可使用 root 管理器安全模式，或在已授权 ADB 和 root 的情况下运行以下命令。

    adb shell su -c "touch /data/adb/modules/nr_timer_star/disable"
    adb reboot

## 交互

- 长按移动数据卡片。保留双卡下方的位置，按双卡列表的左右边距排列，按钮和滑条高度均为 56 个设计单位，上移贴近卡片，下方留出 21 个设计单位。展开时先占位，确认两行分开且位置稳定后淡入。仍可能看到短暂留白或面板高度变化。
- 蓝色表示至少一张卡开启了 5G 偏好。点按统一关闭，全关时点按统一开启。点击先显示目标状态，后台逐卡写入并核对。切换期间暂不接受重复点击。
- 向右拖到 30 分钟、1 小时、2 小时或 8 小时，松手立即临时切换，按松手时间计算截止点。重新拖动只改时长。拖回左端或点按 5G 立即恢复两张卡原来的状态。计时显示为时分秒，预览网页为加速演示。
- 若在其他入口改动 5G 或更换 SIM，检测到不一致时停止原定操作，请手动核对。深度休眠可能延迟恢复。SystemUI 或手机重启会丢失计时，临时设置可能保留。

## 外观和触感

按下 5G 时调用一次系统虚拟按键触感，跟随系统触感设置。按压缩小，松手回弹。按钮和滑条用相同的连续曲线，从用户提供的音量面板截图拟合。没有引入截图或个人信息。第三方 MIUIX 平滑圆角资料只用于理解原理，未确认本机音量面板的内部实现。

高级材质会根据系统模糊设置和宿主视图的模糊模式判断。若系统允许读取「更多设置」的混色参数，会尝试复用。否则在已有模糊背景上使用轻微渐变。普通模式沿用 0.2 的半透明白色。切换系统材质后建议关闭并重新展开面板。网页仅演示两套外观，不调用系统服务。

检查按钮是否对齐下方 SIM 卡左右边缘、是否遮挡卡片以及点击时是否只振动一次。触感、遮挡和系统材质仍需真机验证。

## 真机核验

1. 连续展开收起几次，看 5G 行是否与更多设置重叠。切到 WLAN 确认无残留。
2. 从两张卡均关闭开始，点击一次，等几秒后进入「移动网络 → 5G 网络」检查两个开关。再试一次关闭。状态栏图标不能单独证明偏好设置生效。
3. 将两张卡设为一开一关，拖到 30 分钟，检查是否都关。拖回最左端应恢复一开一关。另做一次完整倒计时测试。
4. 如果失败，请提供以下过滤日志，发出前可遮住个人信息。日志会记录找到的小米接口名、卡槽序号、使用的路径和错误，模块不读取电话号码。

    adb logcat -d -s NrTimer

逐卡优先尝试带明确卡槽参数的小米接口，否则通过 Android 每个订阅的用户网络偏好单独修改 NR 位。不会切换默认上网卡。能否写入由 ROM 权限决定，无法保证小米设置页同步。回读不一致会尝试回退，仍请检查两张卡。未做真机功耗测试。


## 源码构建

Windows，JDK 21（设置 JAVA_HOME），Node.js，Zig 0.13.0 Windows x86_64。解压 Zig 至源码目录下 zig-windows-x86_64-0.13.0，另准备 API 34 android.jar 和 R8 8.3.37 的 r8.jar，放在 build.ps1 旁。运行 build.ps1（请在干净的源码目录中构建）。脚本用 JDK 的 jni.h 配合 ARM64 类型定义，使用 Zig 自带 Clang 和 LLD 交叉编译。check.cjs 检查 ELF、内嵌 DEX、交互预览，提取真实计时代码并用模拟的时钟、闹钟及网络接口测试。测试不覆盖 Android 进程加载和系统权限。

- Zygisk 接口来自 https://github.com/topjohnwu/zygisk-module-sample/blob/7bb941ac8edfcffd1d23761e401c45ca95409dc1/module/jni/zygisk.hpp ，许可见文件头。
- 小米接口及面板识别参考 https://github.com/ReChronoRain/HyperCeiler/blob/f85cae5d79b58b433078c85357e2e6591bd8212f/library/libhook/src/main/java/com/sevtinge/hyperceiler/libhook/rules/systemui/controlcenter/tiles/FiveGTile.java
- https://storage.googleapis.com/r8-releases/raw/8.3.37/r8.jar
- https://github.com/Sable/android-platforms/blob/master/android-34/android.jar
- https://ziglang.org/download/0.13.0/zig-windows-x86_64-0.13.0.zip
