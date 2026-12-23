# Reads a GitHub token from stdin (never from the command line) and logs gh in.
gh auth login --hostname github.com --git-protocol https --with-token || exit 1
gh auth setup-git || exit 1
login=$(gh api user --jq .login 2>/dev/null)
id=$(gh api user --jq .id 2>/dev/null)
[ -n "$(git config --global user.name)" ] || git config --global user.name "${login:-github-user}"
[ -n "$(git config --global user.email)" ] || git config --global user.email "${id}+${login}@users.noreply.github.com"
echo "[ok] Termux is logged in as ${login}"
