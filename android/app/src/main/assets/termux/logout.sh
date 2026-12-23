gh auth logout --hostname github.com >/dev/null 2>&1
rm -f "$HOME/.config/gh/hosts.yml"
git config --global --remove-section 'credential.https://github.com' 2>/dev/null
git config --global --remove-section 'credential.https://gist.github.com' 2>/dev/null
echo "[ok] logged out of GitHub in Termux"
