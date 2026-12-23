# Zip a project into Downloads/ShipGo.  $1 project dir  $2 output zip path  $3 "git" to include .git
set -e
dir="$1"; out="$2"; withgit="${3:-}"
[ -d "$dir" ] || { echo "Project folder not found: $dir"; exit 66; }
[ -d "$HOME/storage/downloads" ] || { echo "Shared storage is not linked. Use Settings > Allow storage access."; exit 66; }
mkdir -p "$(dirname "$out")"
cd "$dir"
if [ "$withgit" = "git" ]; then zip -qr "$out" .; else zip -qr "$out" . -x '.git/*'; fi
echo "[ok] wrote $out ($(du -h "$out" | cut -f1))"
