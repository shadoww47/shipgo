mkdir -p "$HOME/projects"
cd "$HOME/projects" || exit 0
for d in */; do [ -d "$d" ] && echo "${d%/}"; done
