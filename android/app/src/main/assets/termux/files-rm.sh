# Delete one project file (not folders, not .git). $1 = relative path
rel="$1"
case "$rel" in '' | /* | *..* | .git/* | */.git/*) echo "bad path"; exit 64 ;; esac
root="$PWD"
[ -f "$rel" ] || { echo "not a file"; exit 66; }
case "$(realpath -- "$rel")" in "$root"/*) ;; *) echo "outside project"; exit 64 ;; esac
rm -f -- "$rel" && echo "[ok] deleted $rel"
