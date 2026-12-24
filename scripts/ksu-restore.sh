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
rm -f exp5.log cve99491.exec.out cve99491.ksu.out cve99491.out cve99491.sh.out dump.txt go.flag
echo "[*] 正在加载 ksu-a13.ko ..."
(STAGE=5 NO_KMSGLOG=1 ./ksu-load --spray 2048 --cpu 3 --syms $T/kernel-syms.txt >/dev/null 2>&1 &)

i=0
while [ $i -lt 45 ]; do
    sleep 1
    i=$((i+1))
    if grep -q '^kernelsu ' /proc/modules 2>/dev/null; then
        sleep 2
        echo "[+] 加载成功"
        /system/bin/su -c id
        rm -f exp5.log cve99491.*.out dump.txt go.flag
        exit 0
    fi
done

echo "[-] 超时：模块未加载，日志如下"
tail -n 20 $T/exp5.log 2>/dev/null
exit 1
