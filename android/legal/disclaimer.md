# Disclaimer and Open-Source Licenses

**ShipGo for Android** · Effective 22 December 2026

## Disclaimer

- The app is provided "as is", without warranty of any kind. You use it at your own risk.
- Git operations can change or delete work. Although ShipGo saves backup refs before risky operations, keep your own backups of anything important.
- Secret scanning is best-effort and does not find every credential.
- GitLab and Bitbucket are trademarks of GitLab Inc. and Atlassian respectively; ShipGo is not affiliated with them either.
- ShipGo is an independent project. It is **not affiliated with, endorsed by or sponsored by** GitHub, Inc., the Termux project, Google or Anthropic. GitHub, Octocat and the GitHub CLI are trademarks of GitHub, Inc.; Android is a trademark of Google LLC; Termux is a trademark of its respective owners.
- Information shown by the app is not legal, security or financial advice.

## Open-source components

| Component | Used for | Licence |
|---|---|---|
| ShipGo (shipgo.sh) | Backend script run in Termux | MIT |
| ShipGo for Android | This app | MIT |
| AndroidX AppCompat, Fragment, RecyclerView, Browser, DocumentFile, Biometric | App framework, Custom Tabs | Apache License 2.0 |
| Material Components for Android | User interface | Apache License 2.0 |
| Termux (separate app, not bundled) | Runs commands via its RUN_COMMAND intent | GPLv3 with exceptions |
| Git (installed in Termux, not bundled) | Version control | GPLv2 |
| GitHub CLI `gh` (installed in Termux, not bundled) | GitHub sign-in, pull requests, releases | MIT |

Full licence texts: MIT https://opensource.org/license/mit · Apache-2.0 https://www.apache.org/licenses/LICENSE-2.0 · GPLv2/v3 https://www.gnu.org/licenses/.

### MIT Licence (ShipGo)

Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the "Software"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions: the above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
