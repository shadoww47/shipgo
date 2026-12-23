if ! command -v gh >/dev/null 2>&1; then echo "@@NOGH@@"; exit 0; fi
if gh auth status >/dev/null 2>&1; then
  echo "@@LOGIN@@ $(gh api user --jq .login 2>/dev/null)"
else
  echo "@@LOGGEDOUT@@"
fi
