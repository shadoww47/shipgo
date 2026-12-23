#!/data/data/com.termux/files/usr/bin/bash
# shipgo-bridge — runs one command for the ShipGo Android app and streams the
# output back over a loopback socket that the app opened.
#
#   shipgo-bridge PORT NONCE WORKDIR COMMAND [ARGS...]
#
# Protocol (all on 127.0.0.1:PORT):
#   bridge -> app : "<NONCE>\n"                    prove we were started by the app
#   app -> bridge : "OK <base64-stdin-or-empty>\n" optional stdin (e.g. a token)
#   bridge -> app : raw stdout+stderr of COMMAND
#   bridge -> app : "\n@@SHIPGO_EXIT@@ <code>\n"   final line
#
# COMMAND is executed as an argument vector (no shell), so nothing the user types
# in the app can be interpreted as shell syntax. A COMMAND of "shipgo" is mapped
# to the copy installed by the app in ~/.shipgo/bin/shipgo.sh.
PREFIX="${PREFIX:-/data/data/com.termux/files/usr}"
export PATH="$HOME/.shipgo/bin:$PREFIX/bin:$PATH"
export NO_COLOR=1 TERM=dumb GIT_TERMINAL_PROMPT=0 GH_PROMPT_DISABLED=1 GH_NO_UPDATE_NOTIFIER=1

port="$1"; nonce="$2"; dir="$3"
[ "$#" -ge 4 ] || exit 64
shift 3

case "$port" in '' | *[!0-9]*) exit 64 ;; esac
exec 3<>"/dev/tcp/127.0.0.1/$port" || exit 97
printf '%s\n' "$nonce" >&3

IFS= read -r -t 10 -u 3 line || line=""
b64="${line#OK }"

if [ ! -d "$dir" ]; then
  mkdir -p "$dir" 2>/dev/null || { printf 'Folder not found: %s\n' "$dir" >&3; printf '\n@@SHIPGO_EXIT@@ 66\n' >&3; exit 66; }
fi
cd "$dir" || exit 66

if [ "$1" = "shipgo" ]; then
  shift
  set -- bash "$HOME/.shipgo/bin/shipgo.sh" "$@"
fi

if [ -n "$b64" ] && [ "$b64" != "OK" ]; then
  printf '%s' "$b64" | base64 -d | "$@" >&3 2>&1
else
  "$@" >&3 2>&1 </dev/null
fi
rc=$?
printf '\n@@SHIPGO_EXIT@@ %s\n' "$rc" >&3
exec 3>&-
exit "$rc"
