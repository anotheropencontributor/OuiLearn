# Privacy policy

OuiLearn is copyright © 2026 Adil Amarsi and licensed under the GNU General Public License v3.0. It works offline and does not collect, send, or share any personal data. What you do in the app is saved only on your device and in the backups described below. It goes anywhere else only if you export it, share it, report a problem, or have it read aloud by a voice that uses the internet. Each is described below.

## Network access and tracking

The Android app has no `INTERNET` permission in its manifest (`app/src/main/AndroidManifest.xml`). The desktop app and the iPhone and iPad app make no network connections. None of them has advertising, analytics, or tracking libraries. OuiLearn sends nothing you study, type, or set up over the internet.

## What is stored, and where

Your study progress, your review history, your notes, the texts you added to Reading, your own cards, and your settings are stored on your device. On Android they are in the app's database (Room) and settings (DataStore). On a computer they are in OuiLearn's data folder, and on an iPhone or iPad in the app's own folder. [docs/DATA.md](docs/DATA.md) lists every piece and where it is kept.

A word, a text, or a routine that you share to OuiLearn before setup is finished is kept on your device until it opens after setup. It isn't in the backups OuiLearn makes.

The words you open to read about them, for example from a search, from Browse, or in a text, are kept in a list on your device for one week, so you can go back to them. Under **Settings → General → Keep looked-up words** you can keep them until you clear them, or not at all, which deletes the list. You can also remove one word or clear the list on its own page, and a reset deletes it. The list isn't in the backups OuiLearn makes, in what you share, or in the device backups of Android and iOS.

- Backups: when you export a backup or turn on automatic backups under **Settings → Backups and data**, OuiLearn writes the file only to the place you choose, encrypted with AES-256-GCM if you set a password. A backup holds your notes too, with any text you pasted into one, and the texts you added to Reading. Automatic backups, and exports without a password, are not encrypted, so anyone who can open the file can read them.
- Android device backup: Android can include OuiLearn's progress, notes, and settings in the device backup it keeps in your Google account, and restore them on a new phone. Android does this, not OuiLearn, and you can turn it off in your device settings.
- iPhone and iPad backup: iOS includes the app's folder, with your progress, notes, and settings, in the device's iCloud or computer backup, if you use one. An automatic backup folder you pick in iCloud Drive is synced by iOS. The Today widget reads the day's numbers from a file the app writes for it on the device.
- Anki exports are saved where you choose, when you ask for one.
- Pictures of your progress: **Share my progress** makes one when you open it, and it goes only where you send, copy, or save it. It has the dates it covers, French words, how many words you learned or know, and the lessons and texts you finished. It can have the English meaning of one word. Words from your own cards are on it only if you choose them. It never has your name, level, or scores. The same facts can be copied as text, and on a phone or tablet that text goes along with the picture you share. On Android, the last picture you shared stays in the app's cache until you share another or the system clears it.
- Shared routines: **Share this routine** makes a message, and it goes only where you send or copy it. It has the routine's name, its steps, and their days, once in words and once in a code that OuiLearn can read. A routine with several weeks has all of this in plain lines instead of a code. If a step is a text you added to Reading, the whole text is in the message too, and the page says so before you send it. It never has your progress, level, goals, or notes.
- Shared texts: **Share this text** makes a message with a text you added to Reading, its title, level, and source. It goes only where you send or copy it. Reports about the app never have such a text in them.
- Reading aloud: OuiLearn gives the French to be read, which can come from your own cards or texts, to the speech voice of your device. The voice belongs to your device or to a speech app you installed, and its own privacy policy applies. Some voices use the internet. You can choose another in your device settings.
- Problem reports and suggestions: these buttons open a pre-filled issue on GitHub in your browser. Its address carries what you typed, the name of the card or page you are reporting, the app's version, and the name and version of your system, so GitHub receives those when the page opens. The issue is public once you submit it from your GitHub account. Until then, nothing is posted.

## Permissions

- Notifications (`POST_NOTIFICATIONS`), on Android 13 and later, are only requested when you turn on reminders. Android's WorkManager schedules reminders on the device, with no push server. You can turn them off, or take the permission back, in your device settings.
- Background work: WorkManager, the Android library that runs reminders and daily backups, brings four permissions of its own. Android grants them without asking. `RECEIVE_BOOT_COMPLETED` keeps reminders and backups scheduled after the phone restarts, and `WAKE_LOCK` lets one finish before the phone goes back to sleep. `FOREGROUND_SERVICE` and `ACCESS_NETWORK_STATE` are for long jobs and for jobs that wait for a connection, and OuiLearn has neither. `ACCESS_NETWORK_STATE` only tells an app whether the phone is online. Without the `INTERNET` permission, nothing can be sent or received.
- `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` is a permission the app defines for itself, added by AndroidX so that other apps can't send it its own internal messages.

The Android app's tests fail if the built app asks for any permission that is not listed here.

On an iPhone or iPad the app asks for two permissions, each only when you need it:

- Notifications, when you turn on reminders. iOS schedules them on the device.
- Adding to your photos, when you choose to save the picture of your progress there from the share menu. The app can add that picture but can't see your photos.

## Contact

The source code is at <https://github.com/anotheropencontributor/OuiLearn>. For questions about this policy or the app, open an issue on GitHub or contact the maintainer at **amarsiadil@gmail.com**.
