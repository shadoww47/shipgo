# Installs the bundled shipgo.sh into ~/.shipgo/bin. $1 = base64(gzip(shipgo.sh))
set -e
D="$HOME/.shipgo/bin"
mkdir -p "$D"
printf '%s' "$1" | base64 -d | gunzip >"$D/shipgo.sh.new"
bash -n "$D/shipgo.sh.new"
[ -f "$D/shipgo.sh" ] && cp "$D/shipgo.sh" "$D/shipgo.sh.bak"
mv "$D/shipgo.sh.new" "$D/shipgo.sh"
chmod +x "$D/shipgo.sh"
echo "[ok] installed $(bash "$D/shipgo.sh" version 2>&1 | head -n1) -> $D/shipgo.sh"
