# $1 host: github|gitlab|bitbucket
case "$1" in github) h=github.com ;; gitlab) h=gitlab.com ;; bitbucket) h=bitbucket.org ;; *) exit 64 ;; esac
ssh -o BatchMode=yes -o ConnectTimeout=15 -T "git@$h" 2>&1
