# Push a folder / files (delivered as a ZIP) to a new or existing repo.
#  $1 zip path ("" = use the folder as it is)   $2 project dir
#  $3 host: github|gitlab|bitbucket|other        $4 mode: new|existing
#  $5 target: new -> repo name (bitbucket: workspace/slug)   existing -> clone URL
#  $6 visibility: private|public (new only)      $7 branch     $8 commit message
#  $9 extras, comma list: readme,gitignore,license
set -e
zip="$1"; dir="$2"; host="$3"; mode="$4"; target="$5"; vis="${6:-private}"; branch="${7:-main}"; msg="${8:-chore: add files}"; extras="${9:-}"
S="$HOME/.shipgo/bin/shipgo.sh"

git check-ref-format --branch "$branch" >/dev/null 2>&1 || { echo "Invalid branch name: $branch"; exit 64; }
case "$vis" in private | public) ;; *) echo "Invalid visibility"; exit 64 ;; esac
case "$mode" in new | existing) ;; *) echo "Invalid mode"; exit 64 ;; esac

# ---- 1. put the files in place -------------------------------------------------
mkdir -p "$dir"
if [ -n "$zip" ]; then
  [ -f "$zip" ] || { echo "ZIP not found: $zip"; echo "Run Settings > Allow storage access first."; exit 66; }
  tmp="$dir.importing"
  rm -rf "$tmp"; mkdir -p "$tmp"
  unzip -q -o "$zip" -d "$tmp"
  n=$(ls -A "$tmp" | wc -l | tr -d ' ')
  if [ "$n" = "1" ] && [ -d "$tmp/$(ls -A "$tmp")" ] && [ ! -d "$tmp/.git" ]; then
    cp -a "$tmp/$(ls -A "$tmp")/." "$dir/"
  else
    cp -a "$tmp/." "$dir/"
  fi
  rm -rf "$tmp"
  echo "[ok] files placed in $dir"
fi
cd "$dir"
[ -d .git ] || git init -q
if git rev-parse -q --verify HEAD >/dev/null 2>&1; then git checkout -q -B "$branch"; else git symbolic-ref HEAD "refs/heads/$branch"; fi

# ---- 2. optional starter files (never overwrite) ------------------------------
name="$(basename "$dir")"
case ",$extras," in *,readme,*)
  [ -e README.md ] || { printf '# %s\n\nPushed with ShipGo.\n' "$name" >README.md; echo "[ok] README.md"; } ;;
esac
case ",$extras," in *,gitignore,*)
  [ -e .gitignore ] || { cat >.gitignore <<'GI'
# OS / editor
.DS_Store
Thumbs.db
*.swp
.idea/
.vscode/
# Secrets - never commit these
.env
.env.*
!.env.example
*.pem
*.key
*.jks
*.keystore
id_rsa*
# Dependencies and build output
node_modules/
__pycache__/
*.pyc
build/
dist/
.gradle/
*.log
GI
  echo "[ok] .gitignore"; } ;;
esac
case ",$extras," in *,license,*)
  [ -e LICENSE ] || {
    who="$(git config user.name 2>/dev/null || echo 'The authors')"
    cat >LICENSE <<LIC
MIT License

Copyright (c) $(date +%Y) $who

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
LIC
    echo "[ok] LICENSE (MIT)"; } ;;
esac

# ---- 3. stage, scan for secrets, commit ----------------------------------------
[ -n "$(git config user.name)" ] && [ -n "$(git config user.email)" ] || {
  echo "Git identity is not set. Sign in on the Account tab (sets it automatically)."; exit 1; }
git add -A
if ! bash "$S" --yes scan; then
  git reset -q
  echo "Secret scan blocked the upload. Remove the secret (or add the file to .gitignore) and try again."
  exit 3
fi
if git diff --cached --quiet; then echo "Nothing new to commit."; else git commit -q -m "$msg" && echo "[ok] committed: $msg"; fi
git rev-parse -q --verify HEAD >/dev/null 2>&1 || { echo "No files to push."; exit 1; }

# ---- 4. create the remote (new) or attach it (existing) ------------------------
cred_field() { # $1 host-domain  -> prints "user:token" from ~/.git-credentials
  sed -n "s#^https://\([^@]*\)@$1\$#\1#p" "$HOME/.git-credentials" 2>/dev/null | head -n1
}
if [ "$mode" = "new" ]; then
  case "$host" in
    github)
      command -v gh >/dev/null 2>&1 || { echo "GitHub CLI missing. Run Settings > Install ShipGo backend."; exit 1; }
      gh repo create "$target" "--$vis" --source=. --remote=origin --push
      echo "[ok] pushed to GitHub ($vis)"
      [ -n "$zip" ] && rm -f -- "$zip"
      exit 0 ;;
    gitlab)
      uc="$(cred_field gitlab.com)"; tok="${uc#*:}"
      [ -n "$tok" ] || { echo "Add a GitLab token on the Account tab first."; exit 1; }
      resp="$(curl -fsS -H "PRIVATE-TOKEN: $tok" --data-urlencode "name=$target" -d "visibility=$vis" https://gitlab.com/api/v4/projects)" || { echo "GitLab refused to create the project (name taken or token lacks api scope)."; exit 1; }
      url="$(printf '%s' "$resp" | jq -r .http_url_to_repo)" ;;
    bitbucket)
      uc="$(cred_field bitbucket.org)"
      [ -n "$uc" ] || { echo "Add Bitbucket credentials on the Account tab first."; exit 1; }
      case "$target" in */*) ;; *) echo "Bitbucket target must be workspace/repo-slug"; exit 64 ;; esac
      priv=true; [ "$vis" = public ] && priv=false
      curl -fsS -u "$uc" -H 'Content-Type: application/json' -d "{\"scm\":\"git\",\"is_private\":$priv}" "https://api.bitbucket.org/2.0/repositories/$target" >/dev/null || { echo "Bitbucket refused to create the repository."; exit 1; }
      url="https://bitbucket.org/$target.git" ;;
    *) echo "New repositories are supported on GitHub, GitLab and Bitbucket. Use an existing repo URL for other hosts."; exit 64 ;;
  esac
else
  url="$target"
fi

git remote remove origin 2>/dev/null || true
git remote add origin "$url"
git push -u origin "$branch"
echo "[ok] pushed $branch to $url"
[ -n "$zip" ] && rm -f -- "$zip"
exit 0
