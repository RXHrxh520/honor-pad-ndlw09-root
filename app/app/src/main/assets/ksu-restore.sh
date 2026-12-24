#!/system/bin/sh
# SPDX-License-Identifier: MIT
# Copyright (c) 2026 软小寒
# KernelSU root 恢复脚本（重启后在 adb shell 里执行：sh /data/local/tmp/ksu-restore.sh）
T=/data/local/tmp

if grep -q '^kernelsu ' /proc/modules 2>/dev/null; then
    echo "[*] KernelSU 模块已加载"
    /system/bin/su -c id 2>/dev/null || true
    exit 0
fi

u=$(id -u)
if [ "$u" != "2000" ] && [ "$u" != "0" ]; then
    echo "[!] 请从 adb shell 执行本脚本（当前 uid=$u）"
    exit 1
fi

cd $T || exit 1
mkdir -p $T/catch && chmod 777 $T/catch

# 防呆③：同一次开机只允许尝试一次（失败后重跑触发很容易 panic，参考同类项目共识）
BOOT_ID=$(cat /proc/sys/kernel/random/boot_id 2>/dev/null | tr -d '\r\n')
[ -n "$BOOT_ID" ] || BOOT_ID=unknown
GUARD=$T/.ksu_tried_$BOOT_ID
if [ -f "$GUARD" ]; then
    echo "[!] 本次开机已经尝试过加载（$GUARD 存在）。"
    echo "[!] 同一 boot 反复触发 UAF 极易导致内核 panic/重启，请重启设备后再试。"
    exit 2
fi
: > "$GUARD"
rm -f exp5.log cve99491.exec.out cve99491.ksu.out cve99491.out cve99491.sh.out dump.txt go.flag ksu-patched.ko ksu.cfg

# 防呆①：符号表必须在
[ -s $T/kernel-syms.txt ] || { echo "[!] 缺少 $T/kernel-syms.txt，请重新 push 四件套"; exit 1; }
# 防呆②：ko 必须和发布版 MD5 一致（避免 flash 回滚/损坏后把坏 ko 灌进内核）
KO_MD5=$(md5sum $T/ksu-a13.ko 2>/dev/null | cut -d' ' -f1)
if [ "$KO_MD5" != "ecceb39d686bdb2592fcd0af0f8d779c" ]; then
    echo "[!] ksu-a13.ko 校验失败（当前 $KO_MD5），请重新 push 并 sync 后再试"
    exit 1
fi

echo "[*] 正在加载 ksu-a13.ko ..."
(STAGE=5 NO_KMSGLOG=1 ./ksu-load --spray 2048 --cpu 3 --syms $T/kernel-syms.txt >/dev/null 2>&1 &)

i=0
while [ $i -lt 45 ]; do
    sleep 1
    i=$((i+1))
    if grep -q '^kernelsu ' /proc/modules 2>/dev/null; then
        sleep 2
        echo "[+] 加载成功"
        if timeout 3 /system/bin/su -c id 2>/dev/null | grep -q 'uid=0'; then
            /system/bin/su -c id
            RESULT=0
        elif [ -x $T/ksu-grant ] && [ -x $T/ksud ] && [ -x $T/ksu-setlabel ]; then
            echo "[*] 首次部署：授权并安装 ksud 用户态 ..."
            $T/ksu-grant sh -c "mkdir -p /data/adb /data/adb/ksu/bin; cp $T/ksud /data/adb/ksud; chmod 755 /data/adb/ksud; $T/ksu-setlabel /data/adb/ksud u:object_r:ksu_file:s0; /data/adb/ksud install" 2>&1 | tail -6
            sleep 1
            if timeout 3 /system/bin/su -c id 2>&1 | grep -q 'uid=0'; then
                /system/bin/su -c id
                RESULT=0
            else
                echo "[-] 模块已加载，但 su 仍不可用"
                RESULT=1
            fi
        else
            echo "[!] 模块已加载，但 su 尚不可用且缺少 ksud/ksu-grant/ksu-setlabel（见 docs/USAGE.md 第 5 节）"
            RESULT=1
        fi
        rm -f exp5.log cve99491.*.out dump.txt go.flag
        exit $RESULT
    fi
done

echo "[-] 超时：模块未加载，日志如下"
tail -n 20 $T/exp5.log 2>/dev/null
exit 1
