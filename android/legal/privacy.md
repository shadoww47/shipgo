# Privacy Policy

**ShipGo for Android** · Effective 22 December 2026 · Publisher: Shadoww47

ShipGo for Android is a front end for the open-source ShipGo Git tool that runs in Termux on your phone. This policy explains what the app handles, where it goes and how you can remove it. The short version: **we do not run any server, we do not collect your data, and the app contains no ads, analytics, trackers or cloud sync.**

## 1. Who is responsible

The app is published by Shadoww47. Because the app has no back end, the developer does not receive, store or process your personal data. Contact for privacy questions: open an issue at https://github.com/Shadoww47/shipgo/issues (do not post secrets or tokens there).

## 2. What the app handles on your device

| Data | Why | Where it is kept |
|---|---|---|
| GitHub access token (from web login, device code or a token you paste) | To verify your account and sign the GitHub CLI in inside Termux | Encrypted with AES-256-GCM using a key held in the Android Keystore, in this app's private storage |
| GitHub OAuth client ID, optional client secret | Needed for web and device sign-in with *your own* GitHub OAuth app | Client ID in app settings; client secret encrypted like the token |
| GitHub username and sign-in method | Shown on the Account screen | App private storage |
| GitLab / Bitbucket user name (not the token) | To show which account is connected | App private storage |
| Files, folders or ZIPs you choose to push | Packed into a temporary ZIP, copied to **Downloads/ShipGo** so Termux can read it, then pushed | The temporary copy is deleted by ShipGo after a successful push. If a push fails or you cancel it can remain. Delete it yourself |
| Last repository status (project, branch, ahead/behind, change count) | Shown on the optional home-screen widget | App private storage; contains no file contents or secrets |
| Project names and the selected project | To remember which Termux folder to work in | App private storage |
| Theme, colour and crash-log choices | Your preferences | App private storage |
| Crash log (only if you switch it on) | Lets you share a stack trace if you choose to | App private storage; never sent automatically |
| ZIP files you import | Termux cannot read this app's private storage, so a copy is placed in **Downloads/ShipGo** | Shared Downloads folder. Other apps with storage access may be able to read it. Delete it after importing |
| Command output | Shown in the console sheet | Memory only; not saved unless you copy or share it |

## 3. What happens inside Termux

When you tap an action, the app asks Termux to run a command. Termux, the GitHub CLI (`gh`) and Git are separate programs with their own behaviour:

- `gh` stores the token you sign in with in Termux's private files (`~/.config/gh/`). ShipGo passes the token to `gh` through standard input, never on a command line.
- Your repositories live in `~/projects` in Termux. ShipGo only reads and changes the project you select.
- GitLab and Bitbucket credentials you add are saved by Git in Termux's `~/.git-credentials` (a plain-text file readable only by Termux). They are passed to Termux through standard input, never on a command line, and are not kept by the app.
- The SSH key you create is stored in Termux's `~/.ssh`. The private key never leaves Termux; only the public key is shown to you.
- The file editor reads and writes text files inside the selected project folder only, through Termux. Edits stay on your device until you commit and push them. Commit history, branches, issues and pull requests are read with Git and `gh`; issue and pull-request data comes from GitHub and is shown on screen, not stored by the app.
- Setup downloads packages from the Termux package repositories and, optionally, scripts from GitHub.

## 4. Network connections

The app itself connects only to:

- `github.com` and `api.github.com` to sign you in and verify your token.
- A web browser (Custom Tab) when you choose to open github.com or a link.

Inside Termux, Git, the GitHub CLI and `curl` also contact `gitlab.com`, `bitbucket.org` and `api.bitbucket.org` when you push to, or create repositories on, those hosts.

Git and the GitHub CLI inside Termux connect to GitHub when you push, pull, create pull requests or releases. Those connections are governed by GitHub's Privacy Statement (https://docs.github.com/site-policy/privacy-policies/github-general-privacy-statement).

## 5. What we do **not** do

- No advertising, no ad identifiers.
- No analytics or usage tracking, no third-party SDKs that collect data.
- No automatic crash reporting. The optional crash log never leaves your phone unless you share it.
- No cloud sync or cloud backup. Android backup and device-to-device transfer are disabled for this app.
- We do not sell or share personal data.

## 6. Permissions

- **Internet** to talk to GitHub.
- **Run commands in Termux** (`com.termux.permission.RUN_COMMAND`) to execute Git actions. You grant this at runtime and can revoke it in Android settings.
- **Notifications (Android 13 and newer, optional).** Used only if you turn on "Notify when commands finish". Notifications say whether a command succeeded or failed and never contain output.
- **Biometrics / screen lock (optional).** If you turn on the app lock, Android shows its own fingerprint, face or PIN prompt. The app receives only a yes/no result and never sees or stores biometric data.
- **Write to storage (Android 9 and older only)** to place a ZIP in Downloads/ShipGo.

## 7. Your choices and rights

You can at any time:

- Sign out (Account tab). This removes the stored token and signs `gh` out in Termux. On the same tab you can remove GitLab/Bitbucket credentials and delete the SSH key.
- Use **Settings → Delete all app data** to erase the token, settings and logs, and to remove the ShipGo login and script from Termux. Project folders are kept; delete them from the Projects tab.
- Revoke the app's access on GitHub: https://github.com/settings/applications (OAuth) or https://github.com/settings/tokens (tokens).
- Uninstall the app, which removes everything stored by it. Files you exported to Downloads/ShipGo stay until you delete them.

Because the developer holds no data about you, requests for access, correction or erasure under laws such as India's Digital Personal Data Protection Act 2023 or the EU/UK GDPR are fulfilled by the controls above. If you still have a question, open an issue as described in section 1.

## 8. Children

The app is a developer tool and is not directed at children under 16. We do not knowingly collect information from children.

## 9. Security

See the *Security and data deletion* page for how secrets are protected and how to report a vulnerability. No system is perfectly secure; protect your device with a screen lock and keep Termux updated.

## 10. Changes

If the app ever adds a feature that handles data differently (for example optional analytics), this policy will be updated first and the change will require your explicit consent. The effective date is at the top of this page.
