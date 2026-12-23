# Saves a GitLab/Bitbucket credential for HTTPS git. The token is read from stdin only.
#  $1 host: gitlab|bitbucket   $2 username (GitLab: use oauth2; Bitbucket: your username)
host="$1"; user="$2"
case "$host" in gitlab) dom=gitlab.com ;; bitbucket) dom=bitbucket.org ;; *) echo "Unknown host"; exit 64 ;; esac
case "$user" in '' | *[!A-Za-z0-9._-]*) echo "Invalid username"; exit 64 ;; esac
IFS= read -r tok
case "$tok" in '' | *[!A-Za-z0-9._~-]*) echo "Token has unsupported characters or is empty."; exit 64 ;; esac
f="$HOME/.git-credentials"
touch "$f"; chmod 600 "$f"
grep -v "@$dom\$" "$f" >"$f.new" 2>/dev/null
printf 'https://%s:%s@%s\n' "$user" "$tok" "$dom" >>"$f.new"
mv "$f.new" "$f"; chmod 600 "$f"
git config --global credential.helper store
echo "[ok] $dom credential saved for $user"
