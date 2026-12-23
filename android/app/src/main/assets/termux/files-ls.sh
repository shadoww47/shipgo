# List a folder inside the project (cwd = project). $1 = relative folder ("" = root)
rel="$1"
case "$rel" in /* | *..*) echo "bad path"; exit 64 ;; esac
root="$PWD"
[ -d "$root/$rel" ] || { echo "not a folder"; exit 66; }
cd "$root/$rel" || exit 66
case "$(realpath -- .)" in "$root" | "$root"/*) ;; *) echo "outside project"; exit 64 ;; esac
ls -1Ap --group-directories-first | grep -v '^\.git/$'
