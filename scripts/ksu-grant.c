/* SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
 * Copyright (c) 2026 软小寒
 */
#define _GNU_SOURCE
#include <stdio.h>
#include <unistd.h>
#include <sys/syscall.h>
#include <sys/ioctl.h>
#include <errno.h>
#include <string.h>
#include <stdlib.h>
int main(int argc, char **argv) {
    int fd = -1;
    errno = 0;
    long rc = syscall(SYS_reboot, 0xdeadbeef, 0xcafebabe, 0, &fd);
    fprintf(stderr, "reboot rc=%ld errno=%d fd=%d uid=%d euid=%d\n", rc, errno, fd, getuid(), geteuid());
    if (fd < 0) return 1;
    errno = 0;
    long g = ioctl(fd, 0x4b01UL, 0);
    fprintf(stderr, "GRANT_ROOT ioctl=%ld errno=%d uid=%d euid=%d\n", g, errno, getuid(), geteuid());
    close(fd);
    if (argc > 1) { execvp(argv[1], argv + 1); perror("execvp"); return 127; }
    return 0;
}
