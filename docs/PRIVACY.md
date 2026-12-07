# Privacy

Plain statements, each backed by something you can check.

1. **Dochai cannot reach the internet.** No `INTERNET` permission in the merged manifest (guard: `verify*ManifestPermissions`), no
   networking APIs in source (guard: `checkNetworkIsolation`).
2. **Conversations stay on the device.** They are stored in a local database. Nothing is synced.
3. **You control History.** Retention (forever, 90/30/7 days, or don't save), Incognito (nothing is written while on), delete one
   conversation, delete all history, and "Delete all app data" (history, settings, error log, cached exports).
4. **No analytics, no telemetry, no crash reporter, no accounts.**
5. **Backups are off.** `allowBackup=false`; cloud-backup and device-transfer rules exclude every data domain.
6. **The error log has no content.** Diagnostics records time, component, exception class and first stack frame. It is shared only if you
   tap *Share report*, and you can clear it.
7. **Export is yours.** *Export history* writes a JSON file to the app cache and opens the system share sheet; you choose where it goes.
8. **App launching uses a narrow query.** Dochai can see launcher apps (so it can open them) but not every package on the device.

What is not covered: other apps you open, the system share sheet destination you choose, and a rooted or compromised device.
