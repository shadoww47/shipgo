# ShipGo for Android

A Java Android app that drives the ShipGo Git tool running in **Termux**. Push, commit, sync, undo, recover,
PRs, merges and releases from your phone, with secret scanning and protected branches, plus ZIP import/export.

```
┌──────────── ShipGo app (Java) ────────────┐        ┌────────────── Termux ──────────────┐
│ Home · Actions · Projects · Account · Settings │ RUN_COMMAND │ bridge.sh → shipgo.sh / git / gh │
│ 127.0.0.1 one-shot socket (nonce, stdin, live output, exit code) ◄────────────┘        │
└───────────────────────────────────────────┘        └────────────────────────────────────┘
```

* **No server.** The app opens a one-shot loopback socket, asks Termux (RUN_COMMAND intent) to run
  `assets/termux/bridge.sh`, and the bridge streams output back. A random nonce authenticates every call.
* **No shell injection.** Commands travel as argument vectors; user text is never concatenated into a shell string.
* **Backend = this repo's `shipgo.sh`.** Gradle copies it into the APK at build time, so the app ships exactly the
  script that `tests/` covers.

## Sign-in methods

| Method | Needs | Notes |
|---|---|---|
| Web login (OAuth, PKCE) | OAuth app client ID (+ client secret) | Opens a Custom Tab, returns via `shipgo://oauth/callback` |
| Device code | OAuth app client ID with **Device Flow** enabled | No secret needed. Recommended |
| Personal access token | Nothing | Prefer a fine-grained token limited to chosen repos |
| GitHub CLI | Termux set up | Runs `gh auth login --web` in a visible Termux session, then *Check CLI login* |

Create the OAuth app at <https://github.com/settings/developers>: callback URL `shipgo://oauth/callback`, tick *Enable Device Flow*.
Put the client ID in **Settings → GitHub OAuth app**, or bake it in with `-PgithubClientId=...` / repo variable `SHIPGO_OAUTH_CLIENT_ID`.

## First run on the phone

1. Install **Termux from F-Droid or GitHub** (the Play Store build is outdated), open it once.
2. Install the APK, accept the Terms and Privacy Policy.
3. **Settings → Termux setup**: (1) copy-paste the command into Termux (enables `allow-external-apps`),
   (2) grant the command permission, (3) *Install ShipGo backend* (git, gh, zip, jq, shipgo), (4) allow storage access.
4. **Account**: sign in. **Projects**: import a ZIP, clone, or scan Termux. Use **Home** and **Actions**.

## Build the APK

**GitHub Actions (no PC needed):** push this repo to GitHub → *Actions → Android APK → Run workflow* → download
the `shipgo-apk` artifact. For a release-signed APK add repo secrets `SHIPGO_KEYSTORE_BASE64`,
`SHIPGO_KEYSTORE_PASSWORD`, `SHIPGO_KEY_ALIAS`, `SHIPGO_KEY_PASSWORD`.

**Android Studio:** open the `android/` folder (JDK 17, Android SDK 35), let it sync, press *Run*.
Command line with Gradle 8.9: `cd android && gradle assembleDebug`.

## Legal documents

`android/legal/*.md` is the source of truth; `python3 android/scripts/build-legal.py` regenerates the offline HTML in
`app/src/main/assets/legal/` (CI checks they are in sync). Review the governing-law clause (India) and the contact
details before publishing to an app store, and host the Markdown (for example on GitHub Pages) for the store's privacy-policy URL.

## Distribution

* **GitHub Releases:** push a tag like `v1.1.0`. With the signing secrets set, the *Android APK* workflow attaches
  `shipgo-v1.1.0.apk` and its SHA-256.
* **F-Droid:** the app has no proprietary dependencies, no trackers and no ads, and the APK carries no dependency-info blob.
  Store text is in `fastlane/metadata/android/en-US/`; a draft recipe is in `android/fdroid/`. Bump `versionCode`/`versionName`
  in `app/build.gradle`, tag, then open a merge request on fdroiddata.

## More features

* **Push files** (Home or Projects): files, folder or ZIP → new or existing repo on GitHub/GitLab/Bitbucket, public or private,
  branch, message, README/.gitignore/LICENSE. Secret scan first, never forced.
* **SSH key** and **GitLab/Bitbucket tokens** on the Account tab. Tokens for these hosts live in Termux's `~/.git-credentials`.
* **Settings:** Clean or Friendly style, Material You, biometric lock (also blocks screenshots), notifications when commands finish
  while the app is in the background (never include output), home-screen widget (shows the last status the app saw).

## Known limits

* Live output is exact, but interactive prompts are not supported inside the console; `gh auth login` therefore runs in a real Termux session.
* ZIP exchange goes through `Downloads/ShipGo` because Termux cannot read an app's private storage.
* Exported ZIPs are written by Termux, so the app can open the Downloads folder but cannot read them back itself.
