# Dashboard data for the current folder: JSON status, then recent commits.
S="$HOME/.shipgo/bin/shipgo.sh"
if [ ! -f "$S" ]; then echo "@@NOSHIPGO@@"; exit 0; fi
if ! git rev-parse --is-inside-work-tree >/dev/null 2>&1; then echo "@@NOREPO@@"; exit 0; fi
bash "$S" --json status 2>/dev/null
echo
echo "@@LOG@@"
git log --oneline -n 8 2>&1
