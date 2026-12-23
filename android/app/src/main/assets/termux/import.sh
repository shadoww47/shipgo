# Import a ZIP from Downloads/ShipGo into a project folder.
# $1 zip path   $2 project dir   $3 remote URL (optional)
set -e
zip="$1"; dir="$2"; remote="${3:-}"
[ -f "$zip" ] || { echo "ZIP not found: $zip"; echo "Run Settings > Allow storage access in the app first."; exit 66; }
tmp="$dir.importing"
rm -rf "$tmp"; mkdir -p "$tmp" "$dir"
unzip -q -o "$zip" -d "$tmp"
n=$(ls -A "$tmp" | wc -l | tr -d ' ')
if [ "$n" = "1" ] && [ -d "$tmp/$(ls -A "$tmp")" ]; then
  cp -a "$tmp/$(ls -A "$tmp")/." "$dir/"
else
  cp -a "$tmp/." "$dir/"
fi
rm -rf "$tmp"
cd "$dir"
[ -d .git ] || git init -q
if [ -n "$remote" ]; then
  git remote remove origin 2>/dev/null || true
  git remote add origin "$remote"
fi
echo "[ok] imported into $dir"
git status -sb | head -n 6
