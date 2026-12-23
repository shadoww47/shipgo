# ShipGo one-time Termux setup (run through the bridge, so output streams to the app).
echo "== ShipGo Termux setup =="
PROPS="$HOME/.termux/termux.properties"
mkdir -p "$HOME/.termux" "$HOME/projects" "$HOME/.shipgo/bin"
if ! grep -qs '^allow-external-apps *= *true' "$PROPS" 2>/dev/null; then
  [ -f "$PROPS" ] && sed -i '/^#* *allow-external-apps/d' "$PROPS"
  echo 'allow-external-apps = true' >>"$PROPS"
  echo "[ok] allow-external-apps enabled"
else
  echo "[ok] allow-external-apps already enabled"
fi
export DEBIAN_FRONTEND=noninteractive
echo "== updating package lists =="
pkg update -y -o Dpkg::Options::=--force-confold 2>&1 | tail -n 3
echo "== installing git, gh, curl, jq, zip, unzip, openssh =="
pkg install -y -o Dpkg::Options::=--force-confold git gh curl jq zip unzip openssh 2>&1 | tail -n 8
for t in git gh zip unzip; do
  if command -v "$t" >/dev/null 2>&1; then echo "[ok] $t $(command -v "$t")"; else echo "[missing] $t"; fi
done
git config --global init.defaultBranch main
git config --global --get-all safe.directory >/dev/null 2>&1 || git config --global --add safe.directory '*'
if [ -d "$HOME/storage/shared" ]; then echo "[ok] shared storage linked"; else echo "[todo] shared storage not linked: use Settings > Allow storage access"; fi
echo "== done =="
