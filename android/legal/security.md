# Security and Data Deletion

**ShipGo for Android** · Effective 22 December 2026

## How your secrets are protected

- **Token at rest in the app.** Your GitHub token is encrypted with AES-256-GCM. The key is created in the Android Keystore and is not extractable. Android backup and device transfer are switched off for the app.
- **Token to Termux.** The app hands the token to the GitHub CLI through standard input over a one-time connection on `127.0.0.1`. The connection must present a random nonce created for that single command, so other apps cannot pose as Termux. The token is never put in a command-line argument, never written to the app's logs and never shown in the console.
- **No shell injection.** Every command is sent to Termux as an argument vector, not a shell string. Text you type (commit messages, branch names, URLs) cannot be interpreted as shell syntax. Project names are restricted to letters, digits, dot, dash and underscore.
- **Secret scanning.** ShipGo scans staged, working-tree and outgoing changes for credentials before commit and push and reports `file:line` only.
- **Protected branches.** Pushes, force-pushes, amends and deletes on protected branches are blocked, and "yes" alone never unlocks them.
- **Offline legal pages.** Legal documents render in a WebView with JavaScript and network loading disabled.

- **Optional app lock.** When enabled, the app asks for fingerprint, face or screen lock on start and 30 seconds after you leave it, and blocks screenshots and the recent-apps preview.
- **Pushes are scanned and never forced.** The push wizard scans staged files for credentials before committing and aborts if any are found. Pushes to existing repositories use a normal push, so diverged history is refused instead of overwritten.
- **Notifications and widget contain no secrets.** Notifications show only success or failure. The widget shows the project name, branch and counts.

## Things you should know

1. **`allow-external-apps`.** Termux only accepts commands from other apps when this setting is on. Any app that you grant Termux's *run command* permission can then run commands as Termux. Grant it only to apps you trust, and turn the setting off when you do not need it.
2. **`gh` storage.** The GitHub CLI keeps its credential inside Termux's private files. Anyone with access to Termux (or root) can read it. Use a screen lock and a fine-grained token.
3. **Downloads/ShipGo.** Imported ZIPs and exported archives are saved in the shared Downloads folder. Delete them when you are done, especially if they contain private code.
4. **GitLab / Bitbucket credentials and SSH key.** Git stores HTTPS credentials in `~/.git-credentials` inside Termux (plain text, mode 600) and the SSH private key lives in `~/.ssh` without a passphrase. Anyone with access to Termux (or root) can use them. Use tokens with minimal scope and remove them when you stop using the app.
5. **Public repositories.** Anything you push to a public repository can be copied by anyone immediately. Secret scanning is best-effort.
6. **Client secret.** Web login with GitHub normally needs your OAuth app's client secret. Do not reuse a secret that protects anything important; prefer *device code* login, which needs no secret.

## Delete your data

- **Remove host credentials / SSH key** (Account tab) deletes them from Termux. Also delete the key and tokens on the Git host.
- **Sign out** (Account): removes the token from the app and signs `gh` out in Termux.
- **Settings → Delete all app data**: erases the token, Keystore key, settings, project list and crash log, and removes the ShipGo script, GitHub login and Git credential helpers in Termux. Project folders in `~/projects` are kept.
- **Delete projects** from the Projects tab, or run `rm -rf ~/projects/NAME` in Termux.
- **Remove exported ZIPs** from Downloads/ShipGo with any file manager.
- **Revoke access at GitHub:** https://github.com/settings/applications (OAuth apps) and https://github.com/settings/tokens (tokens).
- **Uninstall** the app to remove everything stored by it.

## Reporting a vulnerability

Please report privately through GitHub: https://github.com/Shadoww47/shipgo/security/advisories/new

Include the app version, Android version, steps to reproduce and impact. Please do not open a public issue for security problems and do not include real tokens. We aim to acknowledge reports within 7 days and to publish a fix or mitigation for confirmed issues within 90 days, crediting you if you wish.

## Supported versions

Only the latest release receives security fixes.
