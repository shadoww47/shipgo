# Write stdin to a project file. $1 = relative path. Creates parent folders.
rel="$1"
case "$rel" in '' | /* | *..*) echo "bad path"; exit 64 ;; esac
case "$rel" in .git/* | */.git/* | .git) echo "refusing .git"; exit 64 ;; esac
root="$PWD"
case "$(realpath -m -- "$rel")" in "$root"/*) ;; *) echo "outside project"; exit 64 ;; esac
mkdir -p -- "$(dirname -- "$rel")" || exit 1
case "$(realpath -- "$(dirname -- "$rel")")" in "$root" | "$root"/*) ;; *) echo "outside project"; exit 64 ;; esac
cat >"$rel.shipgo-tmp" && mv -f -- "$rel.shipgo-tmp" "$rel" && echo "[ok] saved $rel"
