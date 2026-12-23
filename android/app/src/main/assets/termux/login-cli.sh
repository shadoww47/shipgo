# Runs in a visible Termux session so you can follow the one-time code.
echo "== GitHub CLI login =="
gh auth login --hostname github.com --git-protocol https --web
gh auth setup-git
echo
echo "Done. Return to the ShipGo app and tap 'Check login'."
printf 'Press Enter to close... '
read -r _
