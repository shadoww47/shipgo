# Uploads the ShipGo public key to GitHub with gh (needs the admin:public_key scope).
k="$HOME/.ssh/id_ed25519_shipgo.pub"
[ -f "$k" ] || { echo "Create the key first."; exit 1; }
gh ssh-key add "$k" --title "ShipGo Android" 2>&1
