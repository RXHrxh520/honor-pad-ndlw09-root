/* SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
 * Copyright (c) 2026 软小寒
 */
#include <sys/xattr.h>
#include <stdio.h>
#include <string.h>
int main(int argc,char**argv){
  if(argc<3) return 2;
  size_t l=strlen(argv[2])+1;
  int r=lsetxattr(argv[1],"security.selinux",argv[2],l,0);
  perror("lsetxattr"); printf("r=%d\n",r);
  return r!=0;
}
