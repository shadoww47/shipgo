# Remove everything ShipGo put in Termux (keeps your project folders).
gh auth logout --hostname github.com >/dev/null 2>&1
rm -f "$HOME/.config/gh/hosts.yml"
git config --global --remove-section 'credential.https://github.com' 2>/dev/null
git config --global --remove-section 'credential.https://gist.github.com' 2>/dev/null
rm -rf "$HOME/.shipgo"
echo "[ok] GitHub login, git credential helpers and ~/.shipgo removed (projects kept)"
for dom in gitlab.com bitbucket.org; do
  [ -f "$HOME/.git-credentials" ] && { grep -v "@$dom\$" "$HOME/.git-credentials" >"$HOME/.git-credentials.new"; mv "$HOME/.git-credentials.new" "$HOME/.git-credentials"; }
done
rm -f "$HOME/.ssh/id_ed25519_shipgo" "$HOME/.ssh/id_ed25519_shipgo.pub"
echo "[ok] GitLab/Bitbucket credentials and the ShipGo SSH key removed"
