# Commit everything and publish the folder as a new GitHub repo.
# $1 repo name   $2 visibility: private|public
set -e
name="$1"; vis="$2"
S="$HOME/.shipgo/bin/shipgo.sh"
git rev-parse --is-inside-work-tree >/dev/null 2>&1 || git init -q
git add -A
bash "$S" --yes scan || { git reset -q; echo "Secret scan blocked the upload. Remove the secret and try again."; exit 3; }
if git diff --cached --quiet; then echo "Nothing new to commit."; else git commit -q -m "chore: initial import" && echo "[ok] committed"; fi
gh repo create "$name" "--$vis" --source=. --remote=origin --push
