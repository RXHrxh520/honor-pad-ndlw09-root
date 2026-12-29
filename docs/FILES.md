# 文件说明（哪个文件是干嘛的、哪些能跑、哪些千万别乱跑）

> 这份文档只有一个目的：**让你在双击 / 执行任何文件之前，先看清楚它是什么、属于哪一层、会不会重启你的设备。**
>
> 本项目只针对 **HONOR Pad X8a（NDL-W09） / MagicOS 10.0.0.155 / Android 16 / 内核 5.15.194-android13-8-gd599c0bde165** 这一组环境。换一台机器、换一个内核，这里的 `.ko`、符号表、偏移补丁**全部作废**。

---

## 一、30 秒看懂：执行顺序与分工

```
你（adb shell，uid=2000）
   │
   └─▶ scripts/ksu-restore.sh        ← 唯一推荐你手动跑的脚本（设备端一键恢复）
          └─▶ ksu-load（由 exploit/ 编译）   ← 真正干活的程序：提权 + 加载模块
                 ├─▶ exploit/exp.c          （CVE-2026-99491：受控的有限内核写原语）
                 ├─▶ exploit/vuln_precheck.h（执行前检查内核版本/环境）
                 ├─▶ exploit/ko_patch.c     （按 KASLR slide 修 ko 重定位）
                 └─▶ exploit/ksu_boot.c     （加载 lkm/ksu-a13.ko + 派发 GRANT_ROOT）
                        ├─▶ lkm/ksu-a13.ko        ← 内核模块（KernelSU）
                        └─▶ lkm/kernel-syms.txt   ← 符号表（找地址用）
   │
   └─▶ su -c id                      ← 验证：出现 u:r:ksu:s0 就是成了
```

**你只需要碰 `/data/local/tmp` 下这四个文件**：`ksu-load`、`ksu-a13.ko`、`kernel-syms.txt`、`ksu-restore.sh`（Release 附件 `ksu-root-files.zip` 里已经打包好）。

**不想碰 adb**：直接装 Release 里的 `Ndlw09TempRoot-v1.0.0-signed.apk`（见下文 2.6 `app/`），上述四件套 + 首次部署辅助文件全部内置在 App 里，由 Shizuku 本地执行。

---

## 二、逐文件说明表

### 2.1 `exploit/` —— 研究代码（C 源码）

| 文件 | 干什么的 | 能不能直接跑 | 风险等级 | 许可 |
|---|---|---|---|---|
| `exploit/exp.c` | **主程序**。先触发 CVE-2026-99491（wacom HID 的 `input_dev` UAF），获得受控的有限内核写原语（定向固定 8 字节写，非任意地址任意值写）；再通过 AVC 决策节点临时放行 `finit_module` 并清模块签名检查，把 `ksu-a13.ko` 灌进内核 | ❌ 是源码不是程序，需要先编译成 `ksu-load` | 🔶 中：会灌内核模块；SELinux 保持 Enforcing，环境不匹配时有小概率内核 panic / 重启 | GPL-2.0-only |
| `exploit/vuln_precheck.h` | 被 `exp.c` 引用。跑之前先核对内核版本、`/dev/uhid`、模块签名状态等 | ❌ 头文件，不单独编译 | ⚪ 无（只读检查） | GPL-2.0-only |
| `exploit/ko_patch.c` | 把 `.ko` 里的符号地址按运行时 **KASLR slide** 重写；`main` 已改名 `ko_patch_cli` 供串接 | ❌ 源码，编进 `ksu-load` | ⚪ 只改内存里的 ko 副本，不写盘 | GPL-2.0-only |
| `exploit/ksu_boot.c` | **KernelSU 阶段**：把修好的 ko 用 `finit_module` 灌进去、等模块 init、crown 管理器、`GRANT_ROOT` | ❌ 源码，编进 `ksu-load` | 🔶 中：会挂载内核模块 | GPL-2.0-only |
| `exploit/ksu_boot.h` | 头文件，声明上面那层用到的结构体 / 函数原型 | ❌ | ⚪ | GPL-2.0-only |

**编译命令**（Android NDK r27 验证过）：

```sh
NDK=$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin
$NDK/aarch64-linux-android24-clang -O2 -g -fPIE -pie \
    -o ksu-load exploit/exp.c exploit/ko_patch.c exploit/ksu_boot.c
```

> 编译出的 `ksu-load` 是 ELF 可执行文件，**不是**用来在电脑上跑的，必须 `adb push` 到设备 `/data/local/tmp/ksu-load` 后在设备上跑。

---

### 2.2 `lkm/` —— 内核模块与符号表

| 文件 | 干什么的 | 能不能直接跑 | 风险等级 | 许可 |
|---|---|---|---|---|
| `lkm/ksu-a13.ko` | **适配好本机内核的 KernelSU 模块**（已补三处结构体偏移：`inode.i_fsnotify_marks` 0x2c0→0x2a0；`task_struct` 整体 +0x70；`crypto_shash` 里 `crypto_tfm` 0x80→0x40）。在 `ksu-restore.sh` 里会被 `ksu-load` 自动用 | ⚠️ 不能手动 `insmod`：它必须由 `ksu-load` 按 KASLR slide 重定位后加载；手动 insmod 会因为地址不对失败甚至 oops | 🔶 中：加载成功即获得 root；失败通常表现为丢回登录界面或冻结重启 | GPL-2.0 |
| `lkm/ksu-a13.orig.ko` | **上游官方未改动的原始构建产物**（SHA-256 `d28d9aef604af9d50a74aa04a8651bf46ed9b2d3ef78a4cddbf7b631a773bb3f`），仅用于对照/研究/复现补丁差异 | ❌ **绝对不要加载它**：偏移不对，加载必崩/重启 | 🔴 高（误用会崩） | GPL-2.0 |
| `lkm/kernel-syms.txt` | 从本机 `vmlinux` 提取的内核符号表（9 KB，约 230 个符号，link-time 地址）。`ksu-load` 用它算 `init_cred`、`commit_creds` 等目标地址 | ❌ 数据文件，给 `ksu-load --syms` 读的 | ⚪ 无 | GPL-2.0 |

---

### 2.3 `scripts/` —— 设备端脚本与小工具

| 文件 | 干什么的 | 能不能直接跑 | 风险等级 | 许可 |
|---|---|---|---|---|
| `scripts/ksu-restore.sh` | **设备端一键恢复脚本**（设备重启后，在 `adb shell` 里 `sh /data/local/tmp/ksu-restore.sh` 即可）。它先检查模块是否已加载；没加载就后台启动 `ksu-load`（`STAGE=5 NO_KMSGLOG=1 --spray 2048 --cpu 3 --syms /data/local/tmp/kernel-syms.txt`），再轮询 `/proc/modules` 最多 45 秒，成功后自动执行 `su -c id` 验证 | ✅ **这是你唯一需要手动执行的脚本**（前提：`/data/local/tmp` 下已放齐四件套，且是 adb shell 身份 uid=2000） | 🔶 中：会触发内核模块加载，环境不匹配时有小概率重启 | PolyForm Noncommercial 1.0.0 |
| `scripts/ksu-grant.c` | 辅助小工具：reboot magic 拿 fd + ioctl `GRANT_ROOT`，给管理器/`ksu` 域授权 | ❌ 源码，需要单独编译；一般流程用不到（`ksu_boot.c` 已内置） | ⚪ 低 | PolyForm Noncommercial 1.0.0 |
| `scripts/ksu-setlabel.c` | 辅助小工具：给文件打 SELinux 标签 `u:object_r:ksu_file:s0`（首次安装 `/data/adb/ksud` 时用） | ❌ 源码，需要单独编译 | ⚪ 低 | PolyForm Noncommercial 1.0.0 |

> ⚠️ **首次在新设备 / 重置后的设备上部署才需要 `ksu-setlabel` 和 `ksud install`**，日常重启后恢复只需 `ksu-restore.sh`。

---

### 2.4 根目录与 `docs/`

| 文件 | 干什么的 | 能不能跑 | 许可 |
|---|---|---|---|
| `README.md` | 项目首页：是什么、怎么用、常见问题、协议说明 | — | CC BY-NC-SA 4.0 |
| `docs/USAGE.md` | **完整使用手册**：从零开始的每一步、编译、首次部署、重启恢复、验证、排查、卸载 | — | CC BY-NC-SA 4.0 |
| `docs/FILES.md` | **本文件**：逐文件说明 + 哪些能跑哪些不能跑 | — | CC BY-NC-SA 4.0 |
| `THIRD_PARTY_NOTICES.md` | **协议适用范围**：本仓库原创部分与上游 GPL-2.0 等第三方许可分开写 | — | CC BY-NC-SA 4.0 |
| `LICENSE` | 混合许可总览：原创文档 CC BY-NC-SA 4.0、原创代码 PolyForm Noncommercial 1.0.0，自 v1.0.0 起生效 | — | 混合许可声明 |
| `softrestart.sh` | **设备端软重启脚本**：只重启 Android 用户态，保留内核模块；日志写入 `/data/local/tmp/ksu-soft.log` | 需要当前已有 `su` 可用；重启期间会短暂断连 | PolyForm Noncommercial 1.0.0 |
| `.gitignore` | 忽略构建产物与本地日志（含未公开的 `docs/WRITEUP.md`） | — | — |

---

### 2.5 Release 附件（不在 git 源码树里）

| 附件 | 干什么的 | 什么时候用 | 风险 |
|---|---|---|---|
| `Ndlw09TempRoot-v1.0.0-signed.apk` | **一键 App（最新签名包）**：包名 `rxh.ndlw09.root`，应用名「临时root」，minSdk 29 / targetSdk 37，内置全部运行文件；含独立「④ 登记管理器」与「⑤ 软重启（保留 Root）」按钮 | 不想连电脑 / 想用 Shizuku 本机一键执行时安装 | 低（界面先确认再执行） |
| `ksu-root-files.zip` | **四件套 + 首次部署辅助**：`ksu-load`、`ksu-a13.ko`、`kernel-syms.txt`、`ksu-restore.sh`，以及 `ksud`、`ksu-grant`、`ksu-setlabel`、`使用说明.txt` | 想直接恢复 root：解压后四件套 push 到 `/data/local/tmp/`；首次部署再把 3 个辅助文件推过去 | 低（按手册执行） |
| `honor-pad-ndlw09-root-v1.0.0-source.tar.gz` | 与 `main` 分支一致的完整源码归档 | 离线查看 / 复查构建 | ⚪ 只读 |
| `SHA256SUMS.txt` | 全部 Release 资产的 SHA-256 | 下载后校验完整性 | ⚪ 只读 |
| `ksu-load` | 编译好的可执行文件（aarch64，约 200 KB） | 手动调试时单独跑 | 🔶 |
| `ksu-a13.ko` / `kernel-syms.txt` / `ksu-restore.sh` | 同仓库内文件，方便单独下载 | — | — |
| `boot-155.img` | 荣耀 OTA 原始 boot 镜像（公开固件，未改动，已排查无个人数据） | 自己解内核做研究 / 核对 | ⚪ 只读参考，**不要刷它**（BL 锁刷不进，也没必要） |
| `kernel-5.15.194-Image` | 从 boot.img 解出的原始 arm64 内核 Image | 复现符号表 / BTF | ⚪ 同上 |
| `kernel-5.15.194-vmlinux.elf` | 还原的未 strip ELF（带符号） | 找偏移 / 反汇编 | ⚪ 同上 |
| `kernel-5.15.194-btf.bin` | BTF 类型信息 | 核对结构体字段偏移 | ⚪ 同上 |

### 2.6 `app/` —— Android 一键 App（源码 + 内置资产）

| 文件 / 目录 | 干什么的 | 能不能直接跑 | 风险 | 许可 |
|---|---|---|---|---|
| `app/`（Gradle 工程） | Android 客户端源码：`app/src/main/java/rxh/ndlw09/root/MainActivity.java`，通过 Shizuku 反射调用 `newProcess` 在**本机**执行 shell；包名 `rxh.ndlw09.root`，应用名「临时root」，minSdk 29 / targetSdk 37 | 需要 Gradle 9.8+ / JDK 17+ / Android SDK Platform 37 构建 `assembleRelease` | ⚪ 源码只读 | PolyForm Noncommercial 1.0.0（原创部分；内置 GPL 资产除外） |
| `app/local.properties.example` | 构建配置模板（SDK 路径 + Release keystore 配置项） | 复制为 `app/local.properties` 后按需修改；**真实的 `local.properties` 已 gitignore，不随仓库分发** | ⚪ 无 | PolyForm Noncommercial 1.0.0 |
| `app/app/src/main/assets/ksu-load` | 内置的提权/加载程序（与本仓库根目录 `ksu-load` 相同，aarch64，由 `exploit/` 编译） | 由 App 部署到 `/data/local/tmp` 后执行；**不要手动乱点** | 🔶 中 | GPL-2.0-only |
| `app/app/src/main/assets/ksu-a13.ko` | 内置的已适配内核模块（同 `lkm/ksu-a13.ko`，MD5 `ecceb39d…`） | 同上，只能经脚本加载 | 🔶 中 | GPL-2.0 |
| `app/app/src/main/assets/kernel-syms.txt` | 内置符号表（同 `lkm/kernel-syms.txt`） | 数据文件 | ⚪ 无 | GPL-2.0 |
| `app/app/src/main/assets/ksu-restore.sh` | 内置恢复脚本（同 `scripts/ksu-restore.sh`） | 由 App 部署后自动执行 | 🔶 中 | PolyForm Noncommercial 1.0.0 |
| `app/app/src/main/assets/ksud` | 首次部署用的用户态（上游 SukiSU-Nova v3.0.0 官方 Release 的 `ksud-aarch64-linux-android`，原样未改，约 8.7 MB） | 只由脚本/子进程自动安装到 `/data/adb/ksud` | ⚪ 低 | **GPL-2.0**（再分发，来源见 `THIRD_PARTY_NOTICES.md` 4.1） |
| `app/app/src/main/assets/ksu-grant` | 本仓库 `scripts/ksu-grant.c` 编译产物（给 `ksu` 域授权） | 只由脚本自动调用 | ⚪ 低 | PolyForm Noncommercial 1.0.0 |
| `app/app/src/main/assets/ksu-setlabel` | 本仓库 `scripts/ksu-setlabel.c` 编译产物（给 `/data/adb/ksud` 打 `u:object_r:ksu_file:s0` 标签） | 只由脚本自动调用 | ⚪ 低 | PolyForm Noncommercial 1.0.0 |

> App 内的 `ASSETS` 与 `MD5S` 两个数组一一对应，任何资产更新都必须同步修改 `MainActivity.java` 里硬编码的 MD5，否则 App 会在部署阶段报「部署校验失败」。

---

## 三、🚩 红线：这几件事千万别干

1. **不要在别的机型 / 别的内核版本上跑 `ksu-restore.sh` 或 `ksu-load`。** 符号地址和结构体偏移全是对着 `5.15.194-android13-8-gd599c0bde165` 定的，别的内核大概率 **oops / 黑屏 / 反复重启**，而且没有对应的恢复手段。
2. **不要手动 `insmod lkm/ksu-a13.ko`。** 它必须先经 `ksu-load` 做 KASLR 重定位；直接 insmod 必失败或崩。
3. **不要加载 `lkm/ksu-a13.orig.ko`。** 那是上游官方未改动的原始对照文件，偏移不对，加载就崩。
4. **不要把 `exploit/` 里的 C 代码当成品跑。** 它们只是源码；`ksu-load` 才是可执行文件（Release 里有编译好的）。
5. **不要在非 adb shell（uid 2000）身份下跑 `ksu-restore.sh`。** 脚本会直接拒绝：`请从 adb shell 执行本脚本`。
6. **不要在没有备用电脑 / 能进 fastboot 之前就乱改系统分区。** 本项目全程不写系统分区（dm-verity + erofs 只读，本来也写不了），只需要 `/data/local/tmp` 与 `/data/adb`。
7. **不要在设备上运行 `ksu-restore.sh` 时同时开其它内核调试操作。** 一次只跑一个。
8. **`boot-155.img` 等厂商产物不要二次分发为自有作品、不要商用。** 见 `THIRD_PARTY_NOTICES.md`。

---

## 四、哪些文件会改设备上的东西？（权限边界）

| 动作 | 改什么 | 重启后还在吗 |
|---|---|---|
| `adb push` 四件套 | `/data/local/tmp/` | 在（`/data` 持久） |
| `ksu-restore.sh` → `ksu-load` | 内核内存、临时 AVC 决策节点，加载 `ksu-a13.ko`（SELinux 始终 Enforcing） | **不在**（内存态，重启即消失，需再跑一次） |
| 模块 init | 自动识别 SukiSU 管理器并 crown（uid 自动识别）、`allow_shell=1` | 模块加载期间有效 |
| `ksu-setlabel` + `ksud install` | `/data/adb/ksud`、`/data/adb/ksu/bin/*` 与 SELinux 标签 | 在（文件持久，但模块仍需每次重启后重新加载） |
| 不碰 | `/system`、`/vendor`、`/boot` 分区（dm-verity 只读） | — |

---

## 五、敏感信息排查记录（内核产物）

时间：2026-12-24，对象：`boot-155.img`、`kernel-5.15.194-Image`、`kernel-5.15.194-vmlinux.elf`、`kernel-5.15.194-btf.bin`

| 检查项 | 方法 | 结果 |
|---|---|---|
| IMEI / MEID / 序列号 | `strings` 搜 `imei`、`serialno`、`serial_no`、`ro.serial`、`meid` | 无命中；15 位纯数字只出现占位符 `222222222222222`、`666666666666666`、`999999999999999`、`076666666666666` |
| MAC / 蓝牙地址 | 正则匹配 `(xx:){5}xx`、搜 `mac_addr`、`bdaddr` | 只有 `00:00:00:00:00:00` 占位 |
| 账号 / 邮箱 | 正则匹配邮箱地址 | 全部是 Linux 上游开源作者邮箱（`linux-usb@vger.kernel.org`、`linux-it@...`、`Jason@zx2c4.com`、`appro@openssl.org`、`dm-devel@redhat.com` 等）与一个 Android HAL 包名 `android.hardware.thermal@2.0-service.qti` |
| 机型 / 系统指纹 | 搜 `EMUI`、`MagicOS`、`HONOR`、`ro.product`、`ro.build.fingerprint` | 无机型指纹；只命中内核自带驱动日志前缀 `honor-lifetime:`（荣耀的显示驱动名，非本机数据） |
| 启动参数（cmdline） | 读 `boot-155.img` 头 `cmdline` 字段 | 为空 |
| 结论 | — | **四个文件均为荣耀公开 OTA 原样提取，未发现任何本机个人数据，可公开分发。** |

---

*本文件最后更新：2026-12-24*