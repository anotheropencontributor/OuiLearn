# Security policy

## Reporting a vulnerability

Please report security problems privately, not in a public issue. On the project's GitHub page, open the **Security** tab and choose **Report a vulnerability** ([direct link](https://github.com/anotheropencontributor/OuiLearn/security/advisories/new)). Only the maintainer can see the report.

Include what you found, the app version (Settings → About OuiLearn), the Android version, and the steps to reproduce it. If you used an AI tool to find it, say so and say what you checked yourself, as [CONTRIBUTING.md](CONTRIBUTING.md) asks.

You should hear back within two weeks. Once a fix is released, the advisory is published with credit to you, unless you'd rather not be named.

## Supported versions

Only the latest release on [GitHub Releases](https://github.com/anotheropencontributor/OuiLearn/releases) gets security fixes. Please check that the problem still happens there before reporting.

## What counts

OuiLearn has no internet permission, no accounts and no server, so most of what matters is on the phone itself. Examples worth reporting:

- A backup file, deck file or shared text that can crash the app, corrupt progress or run code when it is opened
- Weaknesses in encrypted backups (AES-256-GCM with a key derived from your password by PBKDF2; see [docs/DATA.md](docs/DATA.md))
- Another app reading OuiLearn's data, or starting its screens or widget in a way it shouldn't
- Problems in the release signing or in the build and release workflows in `.github/`

A mistake in a card's French or English is not a security issue. Please use **Report a problem with this card** in the app or open an issue.
