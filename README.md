# honor-pad-ndlw09-root

**荣耀平板 X8a（HONOR Pad X8a，型号 NDL-W09）— 基于 CVE-2026-99491 的 KernelSU late-load LKM 方案**

MagicOS 10 / Android 16 / 内核 `5.15.194-android13-8-gd599c0bde165` / Bootloader 锁死。

> 本项目仅用于本机自有设备的内核研究与 Root 可行性验证，不提供任何绕过设备所有权或破解他人设备的能力。刷机/利用有变砖风险，后果自负。

---

## 这是什么

这台平板 BL 锁死、系统分区 dm-verity + erofs 只读，无法通过修改 boot/vendor_boot 获得持久化 root。
本仓库把整条 **运行期 late-load 路线** 固化了下来：

1. **临时 root**：利用 CVE-2026-99491（HID wacom sibling `input_dev` UAF，经 `/dev/uhid` 从 `shell` 域触发），拿到内核任意写能力；
2. **拉宽加载窗口**：通过写 `selinux_state` 内存进入 permissive（`/sys/fs/selinux/enforce` 写需 CAP_MAC_ADMIN 会被 SELinux 拒绝），临时清 `sig_enforce` / `modules_disabled`，完成 `finit_module` 后再恢复 Enforcing；
3. **加载 KernelSU LKM**：使用 SukiSU-Nova v3.0.0 的 `android13-5.15` 模块，但该 ko 编译头文件与目标内核结构体布局不一致，本项目给 ko 打了三组结构体偏移补丁（`inode.i_fsnotify_marks`、`task_struct` 整体 +0x70、`crypto_shash` 内 `crypto_tfm` 偏移）；
4. **收尾**：模块 init 完成 manager crown（uid 自动识别 SukiSU 管理器）、`allow_shell=1`，随后安装 `/data/adb/ksud`（`u:object_r:ksu_file:s0` 标签）并 `ksud install`；
5. **验证**：`su -c id` → `uid=0(root) ... context=u:r:ksu:s0`，`su -v` → `3.0.0:KernelSU`。

## 状态

| 项 | 值 |
|---|---|
| 设备 | HONOR Pad X8a (NDL-W09) |
| 系统 | MagicOS 10.0.0.155 / Android 16 |
| 内核 | 5.15.194-android13-8-gd599c0bde165 (aarch64) |
| BL | 锁死，`/system` 等 dm-verity + erofs 只读 |
| Root 形态 | late-load LKM，运行期有效；真重启后需重跑恢复脚本 |
| SELinux | 启动 Enforcing；仅在加载模块的窗口内临时 permissive，之后恢复 |
| 已验证 | `su -c id` → uid 0 / `u:r:ksu:s0`，`su -v` → 3.0.0:KernelSU |
| 稳定性 | 当前流程一次走通，无 oops，无重启 |

## 目录结构

```
honor-pad-ndlw09-root/
├── exploit/
│   ├── exp.c                  # CVE-2026-99491 完整利用 + KernelSU stage 串接
│   ├── ksu_boot.c             # KSU stage：ko 滑移重定位、安装 ksud、GRANT_ROOT
│   ├── ko_patch.c             # 按运行时 KASLR slide 重写 ko 重定位
│   ├── ksu_boot.h
│   └── vuln_precheck.h        # 漏洞前置检查
├── lkm/
│   ├── ksu-a13.ko             # 已适配本机内核的 KernelSU 模块（可直接用）
│   ├── ksu-a13-unpatched.ko   # 未打结构体补丁的原始模块（对照用）
│   └── ko-syms.txt            # 5.15.194 内核符号表（link-time 地址）
├── scripts/
│   ├── ksu-restore.sh         # 设备端一键恢复（重启后在 adb shell 里跑）
│   ├── ksu_grant.c            # 小工具：reboot magic 拿 fd + ioctl GRANT_ROOT
│   ├── setlabel.c             # 小工具：给文件打 u:object_r:ksu_file:s0 标签
│   └── 使用说明.txt
├── LICENSE                    # MIT
└── README.md
```

## 使用（设备端，重启后恢复 root）

设备端 `/data/local/tmp` 放好四件套即可，无需联网/远程协助：

```sh
# 已在设备上时（adb shell 内）
adb shell sh /data/local/tmp/ksu-restore.sh
```

从零开始（任意电脑）：

```sh
adb push lkm/ksu-a13.ko /data/local/tmp/ksu-a13.ko
adb push scripts/ksu-restore.sh /data/local/tmp/ksu-restore.sh
# ksu-load 由 exploit/ 编译得到（见下）
adb push ksu-load /data/local/tmp/ksu-load
adb push lkm/ko-syms.txt /data/local/tmp/ko-syms.txt
adb shell chmod 755 /data/local/tmp/ksu-load /data/local/tmp/ksu-restore.sh
adb shell sh /data/local/tmp/ksu-restore.sh
```

脚本会：检测 `kernelsu` 是否已加载 → 以 adb shell(uid 2000) 身份跑 `ksu-load` → 轮询 `/proc/modules` → 验证 `su -c id`。

> 日常想重启框架又不想丢 root：`su -c "/data/adb/ksud soft-reboot"`（只重启 Android 用户态，内核模块保留）。

### 首次在新装/重置后的设备上引导

1. 安装 SukiSU-Nova v3.0.0 管理器 APK；
2. `finit_module` 成功后模块会自动 crown 管理器；
3. 加载 ksud aarch64（SukiSU-Nova release 的 `ksud-aarch64-linux-android`）到 `/data/adb/ksud`，`scripts/setlabel.c` 打 `u:object_r:ksu_file:s0`，然后 `su -c /data/adb/ksud install`。

## 编译 exploit

需要 Android NDK（r27 测试过）：

```sh
NDK=$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin
$NDK/aarch64-linux-android24-clang -O2 -g -fPIE -pie \
    -o ksu-load exploit/exp.c exploit/ko_patch.c exploit/ksu_boot.c
```

运行（设备端）：

```sh
cd /data/local/tmp
STAGE=5 NO_KMSGLOG=1 ./ksu-load --spray 2048 --cpu 3 --syms /data/local/tmp/ko-syms.txt
```

## 已知限制 / 未做

- **不跨真重启**：BL 锁死 + dm-verity，无法把启动钩子写进 boot/init；真重启后需要再跑一次 `ksu-restore.sh`。
- **不随系统升级**：内核一换，ko 的三组结构体偏移和符号表就要重做。
- 只验证了本机 `5.15.194-android13-8-gd599c0bde165`；其他内核版本/机型请勿直接套用 ko。

## 致谢 / 第三方

- 利用原始研究：**woshigenm/CVE-2026-99491**（本仓库 `exploit/` 在其基础上改进：全量 kmsg catcher、多轮结构体偏移修正、KernelSU stage 串接）
- KernelSU 模块与用户态：**SukiSU-Nova v3.0.0**（其上游 KernelSU 为 GPL-2.0）
- `exploit/ko_patch.c` 来源：同作者 `CVE-2026-98260`（MIT）

## License

MIT，详见 `LICENSE`。可自由使用、修改、再分发。