# 使用手册（从零到 root，一步一步来）

> 适用设备：**HONOR Pad X8a（型号 NDL-W09）**
> 适用系统：**MagicOS 10.0.0.155 / Android 16**
> 适用内核：**`5.15.194-android13-8-gd599c0bde165`（aarch64）**
> Bootloader 锁死、`/system` 为 erofs + dm-verity 只读 —— 所以本方案是**运行期 late-load（内存态）**，不刷机、不改分区。

> ⚠️ 先读 [FILES.md](FILES.md)：里面写明了每个文件是干嘛的、哪些不能乱跑。

---

## 0. 你需要准备什么

**设备侧**
- 一台 NDL-W09，系统与内核版本和上面**完全一致**（核对方法见第 1 节）。
- 打开「开发者选项 → USB 调试」，用数据线连电脑；电脑上 `adb devices` 能看到 `device`。
- 已安装 **SukiSU-Nova v3.0.0 管理器 APK**（build 35000，arm64-v8a）；日常授权要用。
- 首次部署（新机或恢复出厂后）还需要：`ksud`（SukiSU-Nova v3.0.0 官方 Release 的 `ksud-aarch64-linux-android`，约 8.7 MB）与 `ksu-setlabel` 小工具（源码见 `scripts/ksu-setlabel.c`，Release 的 `ksu-root-files.zip` 已附带）。

**电脑侧**
- 任意装有 `adb` 的电脑（Windows / macOS / Linux 都行，不联网也能用）。
- 仅在你想自己编译 `ksu-load` 时需要 Android NDK（r27 实测通过）。

**四件套**（Release 的 `ksu-root-files.zip` 解压即得）：
```
ksu-load           # 可执行程序：提权 + 加载模块
ksu-a13.ko         # 已适配本机内核的 KernelSU 模块
kernel-syms.txt    # 本机内核符号表（约 9 KB）
ksu-restore.sh     # 一键恢复脚本
```

---

## 0.5 用 Android App 一键执行（推荐，免电脑 / 免公网 adb）

不想每次连电脑敲 adb，可以直接装 Release 里的 **`Ndlw09TempRoot-v1.0.0-signed.apk`**（包名 `rxh.ndlw09.root`，应用名「临时root」，minSdk Android 10 / targetSdk Android 17）：

1. 先装并打开一次 **SukiSU-Nova v3.0.0 管理器 APK**（见第 0 节准备事项）；
2. 安装 `Ndlw09TempRoot-v1.0.0-signed.apk`（若装过旧包名 `com.rxhrxh.ndlw09root` 的 v1.0，先卸载旧包）；
3. 启动 **Shizuku**（已通过无线调试 / 本机 adb 启动并授权；不需要电脑连着，也不需要公网 adb），并确认 Shizuku 正在运行；
4. 打开「临时root」→ 点「① 授权 Shizuku」→ 点「② 一键获取临时 Root」；
5. 等待进度条走完：App 会把内置的 `ksu-load`、`ksu-a13.ko`、`kernel-syms.txt`、`ksu-restore.sh`、`ksud`、`ksu-grant`、`ksu-setlabel` 部署到 `/data/local/tmp` 并执行恢复脚本，完成后明确弹出成功（`uid=0 / u:r:ksu:s0`）或失败原因；
6. 成功后点「③ 打开管理器」给其他 App 授权；若管理器首页显示「未安装」（实际 root 已生效），点独立按钮「④ 登记管理器」，等提示成功后重新打开管理器，正常会显示「工作中 / 越狱模式」。该按钮只在需要时手动点击，不改分区、不装模块，只写 `/data/adb/ksu/.dynamic_managers`。需要软重启时使用仓库根目录的 `softrestart.sh`（或手动执行文档中的软重启命令），它只重启 Android 用户态并保留 Root；不要使用 SukiSU 管理器自带的软重启。

注意：
- App **内置全部所需文件**，不需要你再手工 push 四件套或单独找 `ksud`；
- 与手工脚本共用同一个「同一次开机只允许尝试一次」守卫，失败后请重启平板再点一次，不要在同一开机连点；
- App 只适配本页开头那组固定的 NDL-W09 / MagicOS 10.0.0.155 / 内核版本，其他机型或版本会在启动时提示不匹配。

---

## 1. 先核对版本（非常关键）

```sh
adb shell uname -r
```
必须输出：
```
5.15.194-android13-8-gd599c0bde165
```
再确认系统版本：
```sh
adb shell getprop ro.build.display.id     # 应为 MagicOS 10.0.0.155 对应版本
adb shell getprop ro.product.model        # NDL-W09
```

**只要内核版本号不一样，立刻停手**：`ko`、符号表、偏移补丁全部不通用，硬跑可能黑屏/重启。

---

## 2. 把四件套推到设备

```sh
adb push ksu-load        /data/local/tmp/ksu-load
adb push ksu-a13.ko      /data/local/tmp/ksu-a13.ko
adb push kernel-syms.txt /data/local/tmp/kernel-syms.txt
adb push ksu-restore.sh  /data/local/tmp/ksu-restore.sh
adb shell chmod 755 /data/local/tmp/ksu-load /data/local/tmp/ksu-restore.sh
```

> 放 `/data/local/tmp` 是因为它持久、无需 root 就能写、重启不丢。**不需要联网，不需要远程协助，全部在本地完成。**

---

## 3. 一键恢复 root（每次重启后都跑这一条）

```sh
adb shell sh /data/local/tmp/ksu-restore.sh
```

脚本会做这些事，全程不用你干预：

1. 检查 `/proc/modules` 里有没有 `kernelsu` —— 已加载就直接验证并退出；
2. 确认当前是 adb shell 身份（uid 2000）；
3. 后台启动 `ksu-load`：
   ```
   STAGE=5 NO_KMSGLOG=1 ./ksu-load --spray 2048 --cpu 3 --syms /data/local/tmp/kernel-syms.txt
   ```
4. 每秒轮询一次 `/proc/modules`，最多等 45 秒；
5. 看到 `kernelsu` 出现后再等 2 秒，执行 `su -c id` 验证。

**成功的输出长这样：**
```
[+] 加载成功
uid=0(root) gid=0(root) groups=0(root) context=u:r:ksu:s0
```

**失败了**会打印 `[-] 超时：模块未加载，日志如下` 并 tail `exp5.log`。此时：
- 先`adb shell cat /data/local/tmp/exp5.log` 看最后几十行；
- 不要连续重复跑，等设备稳定后再试一次；
- 失败多次请参考第 6 节排查。

> 极小概率本次加载会导致设备冻结几秒后黑屏重启 —— 这是该内核路线已知的风险，重启后重新执行本步骤即可。**每次重启后内核模块都会消失，这是内存态 root 的固有特性，不是故障。**

---

## 4. 验证 root 真的成了

```sh
adb shell su -c id
adb shell su -v
adb shell su -c "cat /proc/modules | grep kernelsu"
```

期望：
| 命令 | 输出 |
|---|---|
| `su -c id` | `uid=0(root) ... context=u:r:ksu:s0` |
| `su -v` | `3.0.0:KernelSU` |
| `grep kernelsu /proc/modules` | `kernelsu ... (live)` |

然后打开 **SukiSU-Nova 管理器**：应该显示「已授权 / 工作中」，并能给其他 App 授权 root。

---

## 5. 首次在新设备 / 重置后的设备上部署（比日常多几步）

日常重启后只跑第 3 节就行。**只有新装系统或恢复出厂后**，需要把用户态 `ksud` 装好：

1. **装管理器**：安装 SukiSU-Nova v3.0.0 APK。
2. **推 `ksud` 与 `ksu-setlabel`**（Release 的 `ksu-root-files.zip` 内文件名就是 `ksud`、`ksu-setlabel`）：
   ```sh
   adb push ksud /data/local/tmp/ksud
   adb push ksu-setlabel /data/local/tmp/ksu-setlabel
   adb shell chmod 755 /data/local/tmp/ksu-setlabel
   ```
3. **先跑一次恢复脚本**加载模块（第 3 节），模块 init 会自动完成 manager crown（uid 自动识别）并设 `allow_shell=1`。
4. **装 `ksud` 到 `/data/adb` 并打标签**：
   ```sh
   adb shell su -c "mkdir -p /data/adb /data/adb/ksu/bin"
   adb shell su -c "cp /data/local/tmp/ksud /data/adb/ksud"
   adb shell /data/local/tmp/ksu-setlabel /data/adb/ksud u:object_r:ksu_file:s0
   adb shell su -c "chmod 755 /data/adb/ksud"
   adb shell su -c "/data/adb/ksud install"
   ```
   `ksud install` 会把 `ksud`、`su`、`resetprop`、`busybox`、`bootctl` 放到 `/data/adb/ksu/bin/`，并建立 `su` 入口。
5. 再次验证第 4 节的三条命令。

> 如果你不想自己编 `ksu-setlabel`，它只有几十行（`scripts/ksu-setlabel.c`），编译命令和第 7 节一样。

---

## 6. 常见问题排查

| 现象 | 可能原因 | 处理 |
|---|---|---|
| `[-] 超时：模块未加载` | 内核版本不对 / 已被热更新；或本次 `ksu-load` 没触发成功 | 先 `uname -r` 核对；看 `/data/local/tmp/exp5.log` 尾部；确认四件套都在 `/data/local/tmp` 且名字没变 |
| `[!] 请从 adb shell 执行本脚本（当前 uid=xxx）` | 不是 adb shell（uid 2000）身份 | 请改用本项目 App 一键执行，或直接 `adb shell sh /data/local/tmp/ksu-restore.sh`；不要用第三方手机终端 App 直接跑脚本 |
| 加载后黑屏 / 冻结 / 自动重启 | 内核环境不一致，或模块加载窗口撞上系统忙时 | **等它自己恢复（或长按电源键+音量下强制重启）**，重启后核对版本，再跑一次；连续多次失败不要再试 |
| `su` 能用但管理器显示未授权 | `GRANT_ROOT` 没发出去 / 管理器包名没被识别 | 先确认 `su -c id` 是 `u:r:ksu:s0`；再重新跑一次恢复脚本；仍不行看第 5 节 `ksud install` |
| `ksud install` 报权限 / 标签错误 | `/data/adb/ksud` 的 SELinux 标签没打对 | 重新执行 `ksu-setlabel /data/adb/ksud u:object_r:ksu_file:s0` 再 install |
| `finit_module` 报 `Operation not permitted` | 能力检查的 AVC 节点未命中 / 模块签名检查没被关掉 | 重跑整条脚本，不要只手动 insmod |
| 设备上 `/data/local/tmp/ksu-load` 是旧版 | 老版本 `ksu-load` 打印前缀是 `exp_ndl3` | 从 Release 重新 push 新的 `ksu-load`（打印 `ksu-load start`）即可 |

---

## 7. 自己编译 `ksu-load`（可选）

```sh
NDK=$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin
$NDK/aarch64-linux-android24-clang -O2 -g -fPIE -pie \
    -o ksu-load exploit/exp.c exploit/ko_patch.c exploit/ksu_boot.c
```

单独手动跑（调试用）：

```sh
adb shell
cd /data/local/tmp
STAGE=5 NO_KMSGLOG=1 ./ksu-load --spray 2048 --cpu 3 --syms /data/local/tmp/kernel-syms.txt
```

| 参数 | 含义 |
|---|---|
| `STAGE=5` | 跑完整链路：利用 → AVC 节点放行 → 加载 ko → GRANT_ROOT（SELinux 保持 Enforcing） |
| `NO_KMSGLOG=1` | 不额外抓 kmsg 日志（减少开销） |
| `--spray 2048` | 堆喷数量（本机实测值） |
| `--cpu 3` | 绑定到 CPU 3 上执行（本机实测值） |
| `--syms <file>` | 内核符号表路径（`kernel-syms.txt`） |

---

## 8. 日常：怎么少重启

> [!WARNING]
> **不要使用 SukiSU 管理器自带的「软重启」功能。** 该功能不适用于本机型，会导致系统启动失败、绿屏，且模块无法挂载。需要软重启请使用仓库根目录的 `softrestart.sh`，或执行下面的命令。

### 荣耀重启流程与异常处理

荣耀的重启分为三步：

1. 初始化
2. 荣耀之光（很短）
3. 系统启动

冷重启按 1 → 2 → 3 顺序执行，root 权限会丢失；软重启按 2 → 3 顺序执行。

如果第 3 步加载时间异常，可以同时按住电源键与音量下键强制重启。重启后需要重新提权，并删除引起异常的模块；模块文件目录位于 `/data/adb`。

### root 尝试说明

- 每次开机只尝试一次；失败或异常重启后重新获取 root 即可。
- 实测 10 次开机约 6 次成功，属于正常概率波动。
- 运行 root 操作前，请确保 Shizuku 正在运行。

- **想重启框架但不想丢 root**：使用下面的软重启命令（只重启 Android 用户态，内核模块保留）：

  ```sh
  su -M -c 'nohup sh -c "/data/adb/modules/zygisksu/bin/zygiskd exit 2>/dev/null; sleep 1; stop; sleep 5; /data/adb/ksu/bin/ksud post-fs-data; start; /data/adb/ksu/bin/ksud services; sleep 10; /data/adb/ksu/bin/ksud boot-completed" >/data/local/tmp/ksu-soft.log 2>&1 &'
  ```

  这条命令会依次退出 `zygiskd`、停止并重新启动 Android 用户态，然后按 `post-fs-data` → `services` → `boot-completed` 的顺序恢复 `ksud` 服务；日志写入 `/data/local/tmp/ksu-soft.log`。执行后先等十几秒再操作设备，失败时查看该日志。旧的 `ksud soft-reboot` 写法已过时，不要再用。仓库根目录的 `softrestart.sh` 就是这条命令的脚本版，推到设备后可直接执行 `sh /data/local/tmp/softrestart.sh`。

  执行 `softrestart.sh` 时需要 root 权限，在管理器中执行请勾选 root。若执行失败，请将文件移到 `/data/local/tmp` 后再执行；`/data/local/tmp` 中的文件非必要尽量不要删除。
- **真要重启平板**：重启后 root 必丢（模块是内存态），按第 3 节跑一遍脚本即可，**不需要重新推送文件**（`/data/local/tmp` 里的四件套一直都在）。
- **升级系统前请先别升**：内核一换全部作废；本方案不随系统升级适配。

---

## 9. 卸载 / 还原

- 想彻底去掉运行期的 root：**重启平板即可**（模块和 SELinux 状态都是内存态，重启自动消失）。
- 想删掉设备上的文件：
  ```sh
  adb shell rm -f /data/local/tmp/ksu-load /data/local/tmp/ksu-a13.ko /data/local/tmp/kernel-syms.txt /data/local/tmp/ksu-restore.sh
  ```
  以及可选 `adb shell su -c "rm -rf /data/adb/ksud /data/adb/ksu"`（需要先有 root）。
- **全程没有改动任何系统分区**（也改不了：dm-verity + erofs 只读 + BL 锁），所以不存在「刷坏了要救砖」的情况 —— 只要别去动 boot/vendor_boot。

---

## 10. 安全提示

- 本方案只在 **你自己的设备** 上用于内核研究。不要拿别人的设备试。
- 拿到 root 后，SukiSU 管理器就能给任意 App 授权 root，请只给信任的 App。
- 不要在 root 状态下安装来历不明的模块/刷机包。
- 相关协议边界见 [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md)。

---

*本手册最后更新：2026-12-30*