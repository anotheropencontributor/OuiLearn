# Privacy policy

OuiLearn is copyright © 2026 Adil Amarsi and licensed under the GNU General Public License v3.0. It is free and open-source software designed to work entirely offline: OuiLearn does not collect, store, transmit, or share any personal data.

## Network access and tracking

OuiLearn has no `INTERNET` permission in its Android manifest (`app/src/main/AndroidManifest.xml`), no advertisements, no analytics, and no third-party tracking libraries. Nothing you study, type, or configure ever leaves your device over a network.

## On-device storage and backups

All study progress, FSRS card scheduling history, custom cards, and settings are stored locally on your device using AndroidX Room and DataStore (see [docs/DATA.md](docs/DATA.md) for the exact schema and storage details).

- **Manual and scheduled backups**: When you export a backup or enable daily folder backups under **Settings → Backups and data**, OuiLearn writes the archive (optionally encrypted with AES-256-GCM if you set a password) only to the local folder you choose via Android's Storage Access Framework.
- **Android device backup**: Android can include OuiLearn's progress and settings in the device backup it keeps in your Google account, and restore them on a new phone. This is run by Android, not by OuiLearn, and you can turn it off in your device settings.
- **Anki exports**: Deck exports, which only you can initiate, are saved locally to the location you select. You retain full control over where exported files are kept or shared.

## Permissions

- **Notifications (`POST_NOTIFICATIONS`)**: Optional, requested only if you enable daily study reminders in Settings. Reminders are scheduled locally on your device through AndroidX WorkManager without external push notification servers, and you can disable them or revoke the permission at any time in your device settings.

## Contact

Because OuiLearn is open-source software, anyone can inspect the complete repository to verify these practices at <https://github.com/anotheropencontributor/OuiLearn>. For questions about this policy or the app, open an issue on GitHub or contact the maintainer at **amarsiadil@gmail.com**.
