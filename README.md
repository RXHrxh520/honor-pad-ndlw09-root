<p align="center">
  <img src="https://count.getloli.com/get/@RXHrxh520.honor-pad-ndlw09-root?theme=moebooru" alt="" height="72">
</p>

<h1 align="center">honor-pad-ndlw09-root</h1>

<p align="center">
  <b>荣耀平板 X8a（HONOR Pad X8a / NDL-W09）内核级 Root 方案 —— 一次跑通，重启一条脚本恢复</b><br>
  <sub>MagicOS 10.0.0.155 · Android 16 · 内核 5.15.194-android13-8-gd599c0bde165 · Bootloader 锁死 · 不刷机不改分区</sub><br>
  <sub>基于 CVE-2026-99491 + KernelSU / SukiSU-Nova v3.0.0 LKM（late-load 内存态）</sub>
</p>

<p align="center">
  <a href="https://github.com/RXHrxh520/honor-pad-ndlw09-root/releases/latest"><b>⬇ 下载最新 Release（一键 App + 四件套 + 源码 + 内核产物）</b></a>
  &nbsp;·&nbsp;
  <a href="docs/USAGE.md">使用手册</a>
  &nbsp;·&nbsp;
  <a href="docs/FILES.md">文件说明（防瞎跑）</a>
  &nbsp;·&nbsp;
  <a href="THIRD_PARTY_NOTICES.md">协议与第三方</a>
</p>

<p align="center">
  <img src="https://img.shields.io/github/stars/RXHrxh520/honor-pad-ndlw09-root?style=social" alt="Stars">
  <img src="https://img.shields.io/github/downloads/RXHrxh520/honor-pad-ndlw09-root/total?style=social" alt="Downloads">
  <br>
  <img src="https://img.shields.io/github/v/release/RXHrxh520/honor-pad-ndlw09-root?label=%E6%9C%80%E6%96%B0%E7%89%88%E6%9C%AC&color=brightgreen" alt="Release">
  <img src="https://img.shields.io/github/license/RXHrxh520/honor-pad-ndlw09-root?color=brightgreen" alt="License">
  <img src="https://img.shields.io/badge/Android-16-3DDC84?logo=android&logoColor=white" alt="Platform">
  <img src="https://img.shields.io/badge/Kernel-5.15.194--android13--8-blue" alt="Kernel">
  <img src="https://img.shields.io/badge/%E8%AE%BE%E5%A4%87-HONOR%20Pad%20X8a%20NDL--W09-ff69b4" alt="Device">
  <img src="https://img.shields.io/github/last-commit/RXHrxh520/honor-pad-ndlw09-root?color=ff69b4" alt="Last Commit">
</p>

---

> [!IMPORTANT]
> **官方发布说明 · 维护范围声明（请务必读完）**
>
> **仅支持 NDL-W09 / MagicOS 10.0.0.155 这一构建，不适配其他机型或版本；同一构建内会继续修 bug 和改进 App。** 本仓库围绕 **HONOR Pad X8a（NDL-W09）+ MagicOS 10.0.0.155 + 内核 `5.15.194-android13-8-gd599c0bde165`** 这一组固定环境编写与验证：
> - **不扩展适配**：不发布适配其他机型、其他系统版本、其他内核版本、其他构建号的分支或版本，也不接受这类适配请求；
> - **同一构建内可修 bug 和 App**：只针对这组固件组合修复问题、改进 Android App 与文档（当前 Release：v1.0.0）；
> - 如果你的内核版本不是 `5.15.194-android13-8-gd599c0bde165`，本仓库的 `.ko`、符号表、偏移补丁**全部不适用**，**请勿套用**，硬跑可能黑屏 / 反复重启。
>
> **发布渠道**：GitHub 与 Gitee 的 **RXHrxh520/honor-pad-ndlw09-root** 双端同步发布；其它同名仓库、网盘、下载站、镜像站均非本人发布。自行编译请标注「非官方构建」，不要使用官方标识。请核对仓库发布者与 SHA-256。
>
> **协议分三层**：本仓库原创文档用 **CC BY-NC-SA 4.0**，原创代码用 **PolyForm Noncommercial 1.0.0**（均禁止商用，商用需授权）；`exploit/`、`lkm/` 等来自上游开源项目的部分保持各自原有协议（GPL-2.0 等）。自 **v1.0.0** 起生效 —— 详见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

> [!WARNING]
> **不要使用 SukiSU 管理器自带的「软重启」功能。** 该功能不适用于本机型，会导致系统启动失败、绿屏，且模块无法挂载。
>
> 需要软重启请使用仓库根目录的 `softrestart.sh`，或手动执行文档中的软重启命令。执行时需要 root 权限；如果在管理器中执行，请勾选 root。若执行失败，请将文件移到 `/data/local/tmp` 后再执行；`/data/local/tmp` 中的文件非必要尽量不要删除。

## 这是干什么用的

这台荣耀平板 X8a 的 Bootloader 是锁死的，`/system` 是 erofs + dm-verity 只读分区 —— 常规的「刷个改过的 boot.img」「装个 Magisk」这条路**走不通**，也没有任何现成的、针对这台机器内核版本的 root 方案。

本项目把一路调通的**运行期 late-load 方案**完整固化下来：

- 用 **CVE-2026-99491** 获得受控的有限内核写原语（可定向写入固定 8 字节模式，不是任意地址任意值写），通过 AVC 决策节点临时放行 `finit_module`（SELinux 全程保持 Enforcing）；
- 把已适配本机内核的 **KernelSU 模块**（SukiSU-Nova v3.0.0 的 `android13-5.15` ko，已打三处结构体偏移补丁）灌进内核；
- 管理器正常授权，`su -c id` 变 `uid=0(root) / u:r:ksu:s0`，得到**真 root**。

**不刷机、不改任何系统分区、不联网、不需要远程协助。** 每次重启平板后 root 会消失（内存态），在 `adb shell` 里跑一条 `ksu-restore.sh` 就回来了 —— 四件套一直留在 `/data/local/tmp`，不用重推。

## 适用设备与系统（严格匹配）

| 项 | 要求 |
|---|---|
| 设备 | HONOR Pad X8a，型号 **NDL-W09**（aarch64） |
| 系统 | **MagicOS 10.0.0.155** / Android 16 |
| 内核 | **`5.15.194-android13-8-gd599c0bde165`**（`adb shell uname -r` 必须完全一致） |
| Bootloader | 锁死（`ro.boot.flash.locked=1`），不做修改 |
| 系统分区 | erofs + dm-verity 只读，不做修改 |
| 已验证 | `su -c id` → `uid=0(root) context=u:r:ksu:s0`；`su -v` → `3.0.0:KernelSU` |

## 它是怎么工作的（一步看懂）

1. **触发漏洞**：CVE-2026-99491，Wacom HID 驱动 UAF。通过 `/dev/uhid` 创建一对满足配对关系的虚拟触控/手写笔 `input_dev`，销毁其中一个后 `wacom_shared` 中对应指针未清空，形成悬垂指针；堆喷伪造 `input_dev` 占据已释放对象，再向存活设备注入事件，沿悬垂指针操作伪造结构，获得**受控的有限内核写原语**——可对指定内核地址写入固定 8 字节模式（如切换事件字或 8 字节 0），不是任意地址任意值写；
2. **放行加载**：不修改 `selinux_state`，而是把 `selinux_capable` / `selinux_kernel_read_file` 拒绝时生成的 AVC 决策节点标成 `AVD_FLAGS_PERMISSIVE`，只放行本次模块加载（SELinux 保持 Enforcing）；同时清 `sig_enforce` / `modules_disabled`；
3. **适配模块**：上游 `android13-5.15` 的 ko 与这颗内核结构体布局不一致，补三组偏移 —— ① `inode.i_fsnotify_marks` `0x2c0→0x2a0`；② `task_struct` 整体 `+0x70`（13 组字段映射 + `signal`/`thread_node`/`tasks`/`pid`/`real_parent`/`parent`/`cred`/`comm`）；③ `crypto_shash` 内 `crypto_tfm` `0x80→0x40`（`0x91020261→0x91010261`）；`ko_patch` 按运行时 **KASLR slide** 重写重定位；
4. **加载 + 收尾**：`finit_module` 成功后模块 init 自动 crown 管理器（uid 自动识别）、`allow_shell=1`；安装 `/data/adb/ksud`（标签 `u:object_r:ksu_file:s0`）并 `ksud install`；
5. **收尾**：AVC 节点只影响当前这条加载决策，SELinux 一直是 Enforcing，正常使用。

## 上手步骤（第零步 → 第三步）

### 第零步：安装管理器 APK 并打开一次

先安装 **[SukiSU-Nova v3.0.0 管理器 APK](https://github.com/SukiSU-Nova/SukiSU-Nova/releases/tag/v3.0.0)**（arm64-v8a，build 35000），安装后**打开一次**。首次部署（新机或恢复出厂后）还需要 `ksud`（SukiSU-Nova v3.0.0 官方 Release 的 `ksud-aarch64-linux-android`，约 8.7 MB）与 `ksu-setlabel` 小工具，详见 [docs/USAGE.md 第 5 节](docs/USAGE.md)；Android App 已内置这些文件，可跳过手工部署。

> 不装管理器直接跑后面几步，`ensure_ksud()` 会报 `[-] ksu: no manager apk and no /data/adb/ksud`，拿不到 root。

### 第一步：核对内核版本（不一致就停手）

```sh
adb shell uname -r
# 必须输出：5.15.194-android13-8-gd599c0bde165
```

### 第二步：下载 Release，把四件套推到 `/data/local/tmp`

```sh
unzip ksu-root-files.zip -d ksu-root-files
adb push ksu-root-files/ksu-load        /data/local/tmp/ksu-load
adb push ksu-root-files/ksu-a13.ko      /data/local/tmp/ksu-a13.ko
adb push ksu-root-files/kernel-syms.txt /data/local/tmp/kernel-syms.txt
adb push ksu-root-files/ksu-restore.sh  /data/local/tmp/ksu-restore.sh
adb shell chmod 755 /data/local/tmp/ksu-load /data/local/tmp/ksu-restore.sh
```

### 第三步：跑恢复脚本

```sh
adb shell sh /data/local/tmp/ksu-restore.sh
# 成功后输出：
# [+] 加载成功
# uid=0(root) gid=0(root) groups=0(root) context=u:r:ksu:s0
```

以后每次平板重启，**只需要再跑第三步这一条命令**，不用重推文件，也不需要联网。

> 想重启框架又不想丢 root：当前使用下面的软重启命令（只重启 Android 用户态，内核模块保留；日志在 `/data/local/tmp/ksu-soft.log`）：
> ```sh
> su -M -c 'nohup sh -c "/data/adb/modules/zygisksu/bin/zygiskd exit 2>/dev/null; sleep 1; stop; sleep 5; /data/adb/ksu/bin/ksud post-fs-data; start; /data/adb/ksu/bin/ksud services; sleep 10; /data/adb/ksu/bin/ksud boot-completed" >/data/local/tmp/ksu-soft.log 2>&1 &'
> ```
> 首次在新装/重置后的设备上部署、编译、排查、卸载：见 [使用手册 docs/USAGE.md](docs/USAGE.md)。

## 功能亮点

- **真 root**：KernelSU（SukiSU-Nova v3.0.0）框架，`su -v` 显示 `3.0.0:KernelSU`，管理器可正常授权；
- **不写系统分区**：全程只动内核内存与 `/data`，`/system`、`/vendor`、`/boot` 一个字节都不改，重启即干净；
- **设备端自足**：四件套放 `/data/local/tmp`，用 `adb shell` 本地执行，**不联网、不依赖远程协助、不依赖 IP/端口**；
- **一次跑通**：已知的三处结构体偏移差异已全部补齐，`ksu-restore.sh` 一条命令完成「加载 → 轮询 → 验证」；
- **风险已知且可控**：不写系统分区，不存在刷坏分区导致需要救砖；最坏情况是内核 oops 导致黑屏/重启，极端情况下可能丢失未保存数据；同一次开机只尝试一次，失败请重启再试；
- **文件说明透明**：每个文件干什么、能不能手动执行、风险等级都写在 [docs/FILES.md](docs/FILES.md)，照着看不会瞎跑。

## 为什么可以放心用

- **不联网、无遥测**：所有步骤都在你电脑与设备之间通过 adb 完成，不发任何数据给任何人；
- **不写系统分区**：`/system`、`/vendor`、`/boot` 一个字节都不改（dm-verity + erofs 只读也改不了），重启即干净；
- **可逆**：想彻底去掉运行期 root，重启平板即可；要删文件只需删掉 `/data/local/tmp` 下四件套和 `/data/adb/ksu*`；
- **敏感信息已排查**：Release 里的内核产物均从荣耀**公开 OTA 原样提取、未修改**，已扫描确认不含 IMEI / 序列号 / MAC / 账号等本机数据，排查记录见 [docs/FILES.md](docs/FILES.md) 第五节；
- **协议透明**：我们的原创文档是 CC BY-NC-SA 4.0、原创代码是 PolyForm Noncommercial 1.0.0（均禁止商用）；上游 GPL-2.0 部分单独说明在 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)，不混写。

## 常见问题（简版）

| 问题 | 答案 |
|---|---|
| 重启后 root 还在吗？ | 不在。内存态 root 重启即消失，再跑一次 `adb shell sh /data/local/tmp/ksu-restore.sh` 就回来（文件都在 `/data` 不会丢） |
| 需要重新推四件套吗？ | 不需要。只要没恢复出厂 / 没手动删 `/data/local/tmp`，每次重启后只跑脚本 |
| 会不会变砖？ | 不写系统分区，不存在刷坏分区导致需要救砖；最坏情况是内核 oops 导致黑屏/重启，极端情况下可能丢失未保存数据 |
| 为什么偶尔会黑屏/自动重启？ | 在 `finit_module` 窗口内撞上系统忙或环境不符时，5.15 这颗内核可能触发保护性重启，属已知风险，重启后重跑即可 |
| 能用在别的荣耀平板 / 别的系统版本吗？ | **不能**。仅支持 NDL-W09 / MagicOS 10.0.0.155 / `5.15.194-android13-8-gd599c0bde165` 这一构建，不适配其他机型或版本，别硬套 |
| 恢复出厂设置后还能用吗？ | 文件会被清掉，按 [使用手册](docs/USAGE.md) 第 2 节重新推四件套，再按第 5 节装 `ksud` 即可，方案本身不受影响 |
| 管理器显示未授权 / `su` 没反应？ | 先看 `su -c id` 是否是 `u:r:ksu:s0`；再重跑一次恢复脚本；仍不行看手册第 5、6 节 |
| 怎么卸载？ | 重启平板就没了（运行期）；要删文件见手册第 9 节 |
| `ksu-a13.orig.ko` 是干嘛的？ | 上游官方**未改动的原始构建产物**（SHA-256 `d28d9aef…`），仅作对照，**不要加载**，会崩（详见 [docs/FILES.md](docs/FILES.md)） |

## 文档

| 想看什么 | 去哪看 |
|---|---|
| 从零到 root 的完整步骤、首次部署、编译、排查、卸载 | [使用手册 docs/USAGE.md](docs/USAGE.md) |
| 每个文件是干嘛的、哪些能跑哪些不能跑、敏感排查记录 | [文件说明 docs/FILES.md](docs/FILES.md) |
| 哪些协议是我的、哪些是别人的 | [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) |
| 下载四件套与内核产物 | [Releases](https://github.com/RXHrxh520/honor-pad-ndlw09-root/releases/latest) |

## Android App（一键本地执行，免公网 adb）

`app/` 目录提供一款 Android 客户端：**最低 Android 10（API 29），最高 Android 17（API 37）**。App 内置 `ksu-load`、`ksu-a13.ko`、`kernel-syms.txt`、`ksu-restore.sh`、`ksud`、`ksu-grant`、`ksu-setlabel` 全部运行文件，通过 **Shizuku**（由本地 adb / 无线调试启动的 shell 通道）在本机直接执行，不再需要电脑或公网 adb。

> **关于 minSdk 29（Android 10）**：本 App 只服务本项目的目标设备（NDL-W09，Android 16），依赖 Shizuku 的现代 binder/UserService 接口与 Android 10+ 的无线调试、分区存储行为，因此有意把 minSdk 收窄到 29，不再保留 Android 6–9 的兼容分支；纯 `adb shell` 脚本方案不受此限制。

- 下载：最新签名 APK（包名 `rxh.ndlw09.root`，应用名「临时root」）见 [Releases](https://github.com/RXHrxh520/honor-pad-ndlw09-root/releases/latest)
- 构建：`cd app && gradle assembleRelease`（需 Android SDK Platform 37、JDK 17+、Gradle 9.8+；正式签名配置放 `app/local.properties`，模板见 `app/local.properties.example`）
- 使用：启动 Shizuku → 打开 App → 点「① 授权 Shizuku」→ 点「② 一键获取临时 Root」→ 成功后点「③ 打开管理器」；若管理器显示「未安装」，点独立按钮「④ 登记管理器」后再重新打开管理器（该按钮只在手动点击时执行，不改分区、不装模块）；需要保留 Root 重启用户态时使用仓库根目录的 `softrestart.sh`（或手动执行文档中的软重启命令）；不要用管理器自带的软重启
- 脚本遵守「同一次开机只尝试一次」守卫，失败后请重启再试

## LSP / Zygisk 环境建议（个人建议）

- 推荐组合：**Zygisk NEXT 1.5.3 + LSPosed 2.2.3**，直接在 SukiSU 管理器界面安装；该组合已在真机实际运行。
- 如需选择其他环境，请自行适配；Vector 常规版本安装后不会生效。

## 仓库结构

| 目录 / 文件 | 内容 |
|---|---|
| `exploit/` | CVE-2026-99491 利用与 KernelSU 串接源码（`exp.c`、`ksu_boot.c`、`ko_patch.c`、`ksu_boot.h`、`vuln_precheck.h`） |
| `lkm/` | 已适配本机内核的 `ksu-a13.ko`、上游官方未改动的原始对照 `ksu-a13.orig.ko`（SHA-256 `d28d9aef…`）、内核符号表 `kernel-syms.txt` |
| `scripts/` | 设备端恢复脚本 `ksu-restore.sh`，辅助工具 `ksu-grant.c`、`ksu-setlabel.c` |
| `softrestart.sh` | 设备端软重启脚本：只重启 Android 用户态并保留内核模块，日志写入 `/data/local/tmp/ksu-soft.log` |
| `app/` | Android 一键 App（minSdk 29 / targetSdk 37，Shizuku 本地执行）|
| `docs/` | 使用手册 `USAGE.md`、文件说明 `FILES.md`（过程复盘 `WRITEUP.md` 不公开） |
| `README.md` | 本页 |
| `THIRD_PARTY_NOTICES.md` | 协议适用范围与第三方组件说明 |
| `LICENSE` | 混合许可总览：原创文档 CC BY-NC-SA 4.0、原创代码 PolyForm Noncommercial 1.0.0，自 v1.0.0 起生效 |

## 参与贡献 / 归档说明

本项目**仅支持 NDL-W09 / MagicOS 10.0.0.155 / 内核 `5.15.194-android13-8-gd599c0bde165` 这一构建**，仓库已解除归档，并在同一构建内继续修 bug、改进 App 与文档：

- 只接受与本机型 / 本内核相关的 Issue / PR，不接受其他机型或其他内核版本的适配请求；
- 发现问题欢迎提 Issue 或 PR，也可自行 **Fork** 修正；
- 安全问题请私下联系作者，不要在公开 Issue 里贴利用细节。

## 许可协议（混合许可）

**本仓库自 v1.0.0 起采用三层许可，请分开看：**

1. **我们自己的文档 —— CC BY-NC-SA 4.0（禁止商用）**
   - `README.md`、`docs/`、`THIRD_PARTY_NOTICES.md` 等本仓库原创文档；
   - 可非商业使用、修改、再分发，但必须保留署名 `Copyright (c) 2026 软小寒` 和仓库来源，修改后的文档须以相同协议共享；
   - 商业使用须取得作者书面授权。

2. **我们自己的代码 —— PolyForm Noncommercial 1.0.0（禁止商用）**
   - `scripts/ksu-restore.sh`、`scripts/ksu-grant.c`、`scripts/ksu-setlabel.c`、`softrestart.sh`，以及 `app/` 中原创 Java / Kotlin / Gradle 代码与配置（不含 assets 内置 GPL 二进制和内核模块）；
   - 仅限非商业用途；商业使用须取得作者书面授权；
   - 混合许可总览及官方链接见根目录 [`LICENSE`](LICENSE)。

3. **来自上游及第三方的部分 —— 保持原协议（GPL-2.0 等）**
   - `exploit/*.c`、`exploit/*.h`：派生自 [woshigenm/CVE-2026-99491](https://github.com/woshigenm/CVE-2026-99491)，**GPL-2.0-only**（文件头 SPDX 已标注，Copyright (C) 2026 woshigenm）；其中 `ko_patch.c` 最初来自同作者 `CVE-2026-98260`（MIT，两者兼容），本仓库按文件头 GPL-2.0-only 再分发；
   - `lkm/ksu-a13.ko`、`ksu-a13.orig.ko`：KernelSU / SukiSU-Nova v3.0.0，**GPL-2.0**；
   - `lkm/kernel-syms.txt`：内核符号数据，随内核按 **GPL-2.0** 对待；
   - Release 中的内核产物（`boot-155.img`、`kernel-5.15.194-Image`、`kernel-5.15.194-vmlinux.elf`、`kernel-5.15.194-btf.bin`）：从荣耀公开 OTA 原样提取、**未改动**，内核主体 GPL-2.0，荣耀驱动/固件部分版权归 HONOR，仅供同机型研究使用；
   - `ksud`：来自 **SukiSU-Nova v3.0.0 Release** 的官方 `ksud-aarch64-linux-android`（原样未改动），按上游 **GPL-2.0** 随 App 资产（`app/app/src/main/assets/ksud`）与 Release 的 `ksu-root-files.zip` 一并分发，对应源码见 <https://github.com/SukiSU-Nova/SukiSU-Nova>（tag `v3.0.0`）；管理器 APK 不随仓库分发，请到上游官方 Release 下载；
   - `ksu-grant`、`ksu-setlabel`：由本仓库 `scripts/ksu-grant.c`、`scripts/ksu-setlabel.c`（**PolyForm Noncommercial 1.0.0**）编译出的 aarch64 产物，随 App 资产分发，源码就在仓库内。

> 一句话：**原创文档 CC BY-NC-SA 4.0、原创代码 PolyForm Noncommercial 1.0.0，均禁止商用；`exploit/`、`lkm/` 等上游部分是 GPL-2.0 的地盘，改了再发也要按 GPL-2.0 发。**
> 完整分级表、版权与再分发要求见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

## 组件与致谢

| 组件 | 版本 | 在本项目中的角色 | 协议 |
|---|---|---|---|
| [woshigenm/CVE-2026-99491](https://github.com/woshigenm/CVE-2026-99491) | — | 利用链与研究代码来源（本项目在其基础上做全量 kmsg 捕获、多轮偏移修正、KernelSU 串接） | GPL-2.0 |
| woshigenm/CVE-2026-98260 | — | `ko_patch` 工具最初来源 | MIT |
| [KernelSU](https://github.com/tiann/KernelSU) | — | 内核级 root 框架 | GPL-2.0 |
| [SukiSU-Nova](https://github.com/SukiSU-Nova/SukiSU-Nova) | v3.0.0（build 35000；管理器版本号 30000-6） | 提供 `android13-5.15` 内核模块、管理器 APK、`ksud` 用户态 | GPL-2.0 / GPL-3.0 |
| Linux Kernel | 5.15.194 | 目标内核 | GPL-2.0 |

特别感谢 **woshigenm** 公开的 CVE-2026-99491 研究与利用代码 —— 没有那份工作，这份适配无从谈起。

## 项目性质与声明

- 本项目仅为个人爱好，不保证其他机型的维护及可使用性。
- 本项目源码永久公开，不存在闭源版、商业版、付费版或破解版，请认准 GitHub / Gitee 的 `RXHrxh520` 仓库。
- 本方案不会解锁 Bootloader，也不会关闭 AVB 校验；刷写受保护分区会导致启动失败。该机型解锁密钥保存在荣耀 HMS 本地，在无漏洞攻破的情况下无法篡改，且成本极高。

## 免责声明

- 本项目仅供**学习交流与自有设备的内核研究**，请勿用于任何违法用途，请勿用于他人设备。
- 仅严格适用于 **HONOR Pad X8a（NDL-W09）/ MagicOS 10.0.0.155 / 内核 `5.15.194-android13-8-gd599c0bde165`**；其他机型、系统、内核请勿套用，后果自负。
- 利用与加载过程存在已知的冻结 / 黑屏 / 自动重启风险；作者不对任何数据丢失、设备损坏、保修失效或账号风险负责。
- 本项目仅支持 NDL-W09 / MagicOS 10.0.0.155 这一构建，不适配其他机型或版本；同一构建内可能继续修复 bug 与更新 App，但不承诺其他任何维护或支持。
- 官方发布仅限 GitHub / Gitee 的 **RXHrxh520** 仓库，双端同步更新，其他平台均为转载；厂商内核产物版权归原厂所有。

## 联系方式

- 项目仓库：<https://github.com/RXHrxh520/honor-pad-ndlw09-root>
- Release：<https://github.com/RXHrxh520/honor-pad-ndlw09-root/releases/latest>
- 作者 QQ：406992556
- 交流群：235492286（QQ）

> 觉得有用的话，点个 Star 就是最大的支持 ⭐