# 许可协议与第三方组件说明（THIRD_PARTY_NOTICES）

> 适用版本：自 **v1.0.0** 起。

本文件专门用来说明：**哪些东西是我们自己的、按什么协议用；哪些东西来自别人、必须遵循人家的协议。** 两者不要混为一谈。

一句话版本：**仓库里的原创文档是 CC BY-NC-SA 4.0，原创代码是 PolyForm Noncommercial 1.0.0（均禁止商用，商用需授权）；`exploit/` 下的利用代码和 `lkm/` 下的内核模块来自上游开源项目，按它们各自原有的协议（GPL-2.0 等）分发，版权属于原作者。**

---

## 1. 协议适用范围总表

| 范围 | 文件 / 目录 | 协议 | 版权 / 来源 | 能不能商用 / 修改后怎么发 |
|---|---|---|---|---|
| **本仓库原创文档** | `README.md`、`docs/`、`THIRD_PARTY_NOTICES.md`、`LICENSE` | **CC BY-NC-SA 4.0**（见根目录 `LICENSE`） | Copyright (c) 2026 软小寒 | 非商业使用、修改、再分发；必须署名并以相同协议共享；**禁止商用** |
| **本仓库原创代码** | `scripts/ksu-restore.sh`、`scripts/ksu-grant.c`、`scripts/ksu-setlabel.c`、`softrestart.sh`、`app/` 中原创 Java/Kotlin/Gradle 代码与配置（不含 assets 内 GPL 二进制） | **PolyForm Noncommercial 1.0.0**（见根目录 `LICENSE`） | Copyright (c) 2026 软小寒 | 仅限非商业使用；商业使用须取得作者书面授权 |
| **派生自上游的研究代码** | `exploit/exp.c`、`exploit/ko_patch.c`、`exploit/ksu_boot.c`、`exploit/ksu_boot.h`、`exploit/vuln_precheck.h` | **GPL-2.0-only**（文件头 SPDX 已标注） | Copyright (C) 2026 woshigenm，由软小寒修改适配 NDL-W09 | 可以自由使用、修改、再分发；**再分发修改版必须同样以 GPL-2.0 开源并保留版权声明** |
| **KernelSU 内核模块** | `lkm/ksu-a13.ko`（已打结构体补丁）、`lkm/ksu-a13.orig.ko`（上游官方原始构建产物，SHA-256 `d28d9aef…`，仅作对照） | **GPL-2.0** | KernelSU / SukiSU-Nova v3.0.0，Copyright (C) KernelSU 作者及贡献者 | 遵循 GPL-2.0；对应源码见下方第 4 节 |
| **内核符号表数据** | `lkm/kernel-syms.txt` | **GPL-2.0**（随内核符号数据） | 由本机 `vmlinux` 提取，只有符号名与地址，不含设备私有数据 | 属于内核衍生的数据表，随本项目按 GPL-2.0 对待 |
| **厂商内核产物（仅 Release 附件，不在 git 源码树里）** | `boot-155.img`、`kernel-5.15.194-Image`、`kernel-5.15.194-vmlinux.elf`、`kernel-5.15.194-btf.bin` | 内核主体 **GPL-2.0**；厂商驱动/固件部分版权归 **荣耀（HONOR）** | 从荣耀官方公开 OTA 全量包（`update.hihonorcdn.com`）原样提取，**未做任何修改** | 仅供同机型学习研究、恢复用途；请勿商用或二次分发为自有作品 |
| **用户态组件（随 App / 发布包再分发）** | `app/app/src/main/assets/ksud`（即上游 `ksud-aarch64-linux-android`，原样未改动，亦打包进 Release 的 `ksu-root-files.zip`）、`app/app/src/main/assets/ksu-grant`、`app/app/src/main/assets/ksu-setlabel` | `ksud` 为 **GPL-2.0**；`ksu-grant`/`ksu-setlabel` 为本仓库 PolyForm Noncommercial 源码的编译产物 | `ksud`：SukiSU-Nova v3.0.0 官方 Release（<https://github.com/SukiSU-Nova/SukiSU-Nova/releases/tag/v3.0.0>）；小工具：本仓库 `scripts/*.c` | `ksud` 按 GPL-2.0 原样再分发，对应源码见上游仓库 tag `v3.0.0`；管理器 APK 不在仓库内，仅给官方链接 |

> ⚠️ **注意**：仓库根目录的 `LICENSE` 只覆盖「本仓库原创部分」。`exploit/` 和 `lkm/` 里文件的许可证以**各自文件头部的 SPDX 标注**以及本文件为准。因为 GPL-2.0 具有传染性，如果你把 `exploit/` 的代码拿来改了再发布，那一份也必须以 GPL-2.0 发布。

---

## 2. 本仓库原创部分（非商业许可）

### 2.1 文档 —— CC BY-NC-SA 4.0

- `README.md`、`docs/FILES.md`、`docs/USAGE.md`、`THIRD_PARTY_NOTICES.md`
- 保留署名 `Copyright (c) 2026 软小寒` 和本仓库来源；**不得用于商业目的**；修改后的文档须以相同协议共享。
- 许可全文：<https://creativecommons.org/licenses/by-nc-sa/4.0/legalcode>

### 2.2 原创代码 —— PolyForm Noncommercial 1.0.0

- `scripts/ksu-restore.sh`（设备端一键恢复脚本）
- `scripts/ksu-grant.c`（小工具：reboot magic 拿 fd + ioctl `GRANT_ROOT`）
- `scripts/ksu-setlabel.c`（小工具：给文件打 `u:object_r:ksu_file:s0` 标签）
- `softrestart.sh`（设备端软重启脚本）
- `app/` 中本仓库原创的 Java / Kotlin / Gradle 代码和配置（**不含** `app/app/src/main/assets/` 内置的 GPL-2.0 二进制和内核模块）
- 仅限**非商业用途**；商业使用必须取得作者书面授权（联系方式见 `README.md`）。
- 许可全文：<https://polyformproject.org/licenses/noncommercial/1.0.0/>

混合许可总览见根目录 [`LICENSE`](LICENSE)。

---

## 3. 派生自上游的研究代码（GPL-2.0-only）

| 文件 | 上游 | 我们改了什么 |
|---|---|---|
| `exploit/exp.c` | [woshigenm/CVE-2026-99491](https://github.com/woshigenm/CVE-2026-99491) | 适配本机内核：打印前缀改成 `ksu-load`，串接 KernelSU stage、补全 kmsg 捕获与多轮偏移修正 |
| `exploit/ko_patch.c` | 同仓库 `src/ko_patch.c`（上游注明其源自同作者项目 `CVE-2026-98260`，那部分最初以 MIT 发布） | 函数 `main` 改名为 `ko_patch_cli`，按运行时 KASLR slide 重写 ko 重定位；本仓库副本文件头按上游当前版本标为 GPL-2.0-only，**两种协议兼容，我们按文件头 GPL-2.0-only 再分发** |
| `exploit/ksu_boot.c` | 同仓库 `src/ksu_boot25.c` 等 | 适配 NDL-W09：`finit_module` 成功后 crown 管理器、装 `ksud`、发 `GRANT_ROOT` |
| `exploit/ksu_boot.h`、`exploit/vuln_precheck.h` | 同仓库 | 原样沿用 / 少量适配 |

上游仓库整体以 **GPL-2.0** 发布（`LICENSE` 为 GNU GPL v2 全文），以上文件头部均有 `SPDX-License-Identifier: GPL-2.0-only` 与 `Copyright (C) 2026 woshigenm` 声明，**我们没有删除这些声明**。

---

## 4. KernelSU 内核模块（GPL-2.0）

| 项 | 说明 |
|---|---|
| 文件 | `lkm/ksu-a13.ko`（已适配本机）、`lkm/ksu-a13.orig.ko`（上游官方原始构建产物，SHA-256 `d28d9aef…`，仅作对照） |
| 来源 | SukiSU-Nova v3.0.0 的 `android13-5.15` 构建产物（`ksu` 模块），上游为 KernelSU |
| 许可证 | GPL-2.0（KernelSU 项目协议） |
| 是否修改 | `ksu-a13.ko` 在二进制层面打了三组结构体偏移补丁：① `inode.i_fsnotify_marks` 0x2c0→0x2a0；② `task_struct` 整体 +0x70；③ `crypto_shash` 内 `crypto_tfm` 0x80→0x40。改动点全部记录在公开文档里 |
| 对应源码获取 | 上游源码：<https://github.com/SukiSU-Nova/SukiSU-Nova>（tag `v3.0.0`）；本仓库的改动以文档描述的偏移补丁形式给出，可据此复现；`ksu-a13.orig.ko` 是与官方 v3.0.0 原始构建产物一致的未改动文件，可自行对比 |
| 用户态 `ksud` | 取自 **SukiSU-Nova v3.0.0 官方 Release** 的 `ksud-aarch64-linux-android`，**原样未改动**（SHA-256 见 Release 的 `SHA256SUMS.txt` / 下文 4.1）。随 App 资产 `app/app/src/main/assets/ksud` 和 Release 的 `ksu-root-files.zip` 以 GPL-2.0 再分发；对应源码：<https://github.com/SukiSU-Nova/SukiSU-Nova>（tag `v3.0.0`），构建方式见上游仓库说明 |

### 4.1 随 App / 发布包再分发的用户态二进制（GPL 合规说明）

App 需要在本机免电脑完成加载与首次部署，因此把下列用户态二进制作为资产打进了 APK（`app/app/src/main/assets/`）和 `ksu-root-files.zip`：

| 资产文件 | 来源 | 是否修改 | 协议 | 对应源码 |
|---|---|---|---|---|
| `ksud` | SukiSU-Nova v3.0.0 官方 Release 的 `ksud-aarch64-linux-android` | 原样，未改动 | GPL-2.0（KernelSU 用户态） | <https://github.com/SukiSU-Nova/SukiSU-Nova>（tag `v3.0.0`） |
| `ksu-grant` | 本仓库 `scripts/ksu-grant.c` 编译产物 | 由本仓库源码编译 | PolyForm Noncommercial 1.0.0 | 本仓库 `scripts/ksu-grant.c` |
| `ksu-setlabel` | 本仓库 `scripts/ksu-setlabel.c` 编译产物 | 由本仓库源码编译 | PolyForm Noncommercial 1.0.0 | 本仓库 `scripts/ksu-setlabel.c` |
| `ksu-load` | 本仓库 `exploit/*.c` 编译产物（GPL-2.0-only），仓库根目录及 App assets 中附带 | 由本仓库源码编译 | GPL-2.0-only | 本仓库 `exploit/` |

SukiSU-Nova 管理器 APK 本身不在本仓库 / APK 内，仍请到官方 Release 自行下载安装。若你是上游权利人并对上述再分发方式有异议，请通过 README 的联系方式联系，我们会配合调整。

---

## 5. 厂商内核产物（Release 附件）

发布到 GitHub Release 的以下文件是**从荣耀官方公开 OTA 包原样提取**的，没有改动过任何字节，也没有做过任何个人化：

| 附件名 | 原始来源 | 说明 | 排查结果 |
|---|---|---|---|
| `boot-155.img` | OTA `boot` 分区镜像 | 含内核 + ramdisk，`bootimg` 头 cmdline 为空 | 无 IMEI / 序列号 / MAC / 账号 / 机型用户数据 |
| `kernel-5.15.194-Image` | 从 boot.img 解出的原始 arm64 `Image` | 内核本体 | 同上 |
| `kernel-5.15.194-vmlinux.elf` | 由 Image 还原的未 strip ELF | 调试符号 / kallsyms 分析用 | 同上 |
| `kernel-5.15.194-btf.bin` | 从 vmlinux 抽出的 BTF 类型信息 | 结构体偏移核对用 | 同上 |

排查方式与结论见 `docs/FILES.md` 末尾「敏感信息排查记录」：对 4 个文件做了关键字扫描（IMEI/MEID/serialno/MAC/OAID/UDID/EMUI/MagicOS/HONOR/账号等）、15 位纯数字扫描、MAC 格式扫描、邮箱扫描。结果仅命中 Linux 内核通用字符串、占位符（`222222222222222`、`666666666666666`、`999999999999999`、`076666666666666`）、全零 MAC（`00:00:00:00:00:00`）以及上游开源作者邮箱（`linux-usb@vger.kernel.org`、`Jason@zx2c4.com` 等）。**不含任何本机个人数据，也无荣耀机型指纹 / EMUI 标识字符串。**

内核主体按 GPL-2.0 分发；荣耀自有的驱动与固件部分版权归荣耀所有，本仓库仅出于同机型学习研究目的原样转载，**请勿商用、请勿抹去版权后二次分发**。

---

## 6. 上游组件一览（致谢）

| 组件 | 版本 / 说明 | 协议 | 地址 |
|---|---|---|---|
| **CVE-2026-99491**（woshigenm） | 本方案利用链的来源（HID wacom sibling `input_dev` UAF） | GPL-2.0 | <https://github.com/woshigenm/CVE-2026-99491> |
| **CVE-2026-98260**（woshigenm） | `ko_patch` 工具最初来源 | MIT | 同作者项目 |
| **KernelSU** | 内核级 root 框架 | GPL-2.0 | <https://github.com/tiann/KernelSU> |
| **SukiSU-Nova** | 提供 `android13-5.15` ko 与管理器 v3.0.0（build 35000） | GPL-2.0 / GPL-3.0 | <https://github.com/SukiSU-Nova/SukiSU-Nova> |
| **Linux Kernel 5.15.194** | 目标内核 | GPL-2.0 | <https://www.kernel.org> |
| **Shizuku API**（`dev.rikka.shizuku:api` / `provider` 13.1.5） | Android App 的本地 shell 通道（仅编译进 APK，不修改） | Apache-2.0 | <https://github.com/RikkaApps/Shizuku> |

---

## 7. 我不保留 / 不提供的东西

- 不提供其他机型的 ko、偏移表、符号表（本项目仅支持这一构建，不扩展其他机型/版本适配，见 README 的维护范围声明）。
- 不提供 SukiSU 管理器 APK（请走上游官方 Release）；Android App 的 assets 里为首次部署方便内置了上游 GPL 协议的 `ksud` 二进制（来源：SukiSU-Nova v3.0.0 Release，`ksud-aarch64-linux-android`），仅按上游协议原样随 App 分发。
- 不提供任何绕过设备所有权的手段；本项目只用于自有设备的内核研究。

---

*本文件最后更新：2026-12-24*