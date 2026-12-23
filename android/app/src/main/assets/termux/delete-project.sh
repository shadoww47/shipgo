# $1 = project folder name inside ~/projects (already validated by the app)
case "$1" in '' | . | .. | */* | .*) echo "Refusing: bad name"; exit 64 ;; esac
[ -d "$HOME/projects/$1" ] || { echo "Not found"; exit 66; }
rm -rf -- "$HOME/projects/$1" && echo "[ok] deleted ~/projects/$1"
