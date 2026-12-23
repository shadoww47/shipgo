echo "Allow storage access when Android asks, then return to ShipGo."
termux-setup-storage
sleep 4
ls "$HOME/storage" 2>/dev/null && echo "[ok] storage linked"
printf 'Press Enter to close... '
read -r _
