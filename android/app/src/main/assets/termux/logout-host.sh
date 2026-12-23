# $1 host: gitlab|bitbucket
case "$1" in gitlab) dom=gitlab.com ;; bitbucket) dom=bitbucket.org ;; *) echo "Unknown host"; exit 64 ;; esac
f="$HOME/.git-credentials"
[ -f "$f" ] && { grep -v "@$dom\$" "$f" >"$f.new"; mv "$f.new" "$f"; chmod 600 "$f"; }
echo "[ok] removed $dom credential"
