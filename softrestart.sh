#!/system/bin/sh
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
# Copyright (c) 2026 软小寒
su -M -c 'nohup sh -c "/data/adb/modules/zygisksu/bin/zygiskd exit 2>/dev/null; sleep 1; stop; sleep 5; /data/adb/ksu/bin/ksud post-fs-data; start; /data/adb/ksu/bin/ksud services; sleep 10; /data/adb/ksu/bin/ksud boot-completed" >/data/local/tmp/ksu-soft.log 2>&1 &'