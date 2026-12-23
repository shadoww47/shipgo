# Print a text file from the project. $1 = relative path
rel="$1"
case "$rel" in '' | /* | *..*) echo "bad path"; exit 64 ;; esac
root="$PWD"
[ -f "$rel" ] || { echo "not a file"; exit 66; }
case "$(realpath -- "$rel")" in "$root"/*) ;; *) echo "outside project"; exit 64 ;; esac
case "$rel" in .git/* | */.git/*) echo "refusing .git"; exit 64 ;; esac
sz=$(wc -c <"$rel" | tr -d ' ')
[ "$sz" -le 200000 ] || { echo "@@TOOBIG@@"; exit 0; }
if [ "$sz" -gt 0 ] && ! grep -Iq . "$rel"; then echo "@@BINARY@@"; exit 0; fi
cat -- "$rel"
