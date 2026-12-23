# Creates (or reuses) an SSH key for ShipGo and prints the public key.
set -e
mkdir -p "$HOME/.ssh"; chmod 700 "$HOME/.ssh"
k="$HOME/.ssh/id_ed25519_shipgo"
if [ ! -f "$k" ]; then
  ssh-keygen -q -t ed25519 -N "" -C "shipgo-android" -f "$k"
  echo "[ok] new ed25519 key created"
else
  echo "[ok] using existing key"
fi
c="$HOME/.ssh/config"
touch "$c"; chmod 600 "$c"
if ! grep -q '# shipgo-managed' "$c"; then
  cat >>"$c" <<CFG
# shipgo-managed
Host github.com gitlab.com bitbucket.org
  IdentityFile $k
  IdentitiesOnly yes
  StrictHostKeyChecking accept-new
CFG
fi
echo "@@PUBKEY@@ $(cut -d' ' -f1,2 "$k.pub")"
