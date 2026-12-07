# Permissions

## Phase 1: none

The merged manifest has no `<uses-permission>` entries. The build verifies this:

- `config/permissions-allowlist.txt` lists the permissions allowed in the current phase (empty now).
- `./gradlew verifyDebugManifestPermissions verifyReleaseManifestPermissions` (also part of `check`) fails on anything else.
- The guard ignores the app-private `<applicationId>.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` that AndroidX Core adds; it is not
  something the user is asked about, and the Settings screen hides it for the same reason.
- **Settings ▸ Permissions** reads the installed package at runtime and shows what it really requests, including a clear warning if
  `INTERNET` is ever present.

| Need | How Phase 1 does it | Permission |
|---|---|---|
| Time, date | `java.time` and the system clock | none |
| Battery | sticky `ACTION_BATTERY_CHANGED` broadcast, `PowerManager` | none |
| Launch apps | `<queries>` for the launcher intent, `getLaunchIntentForPackage` | none (`QUERY_ALL_PACKAGES` is never used) |
| Share an export | `FileProvider` + share sheet | none |
| Locale picker | `localeConfig` | none |

## Later phases (not implemented)
Each is added to the allowlist in the same change that introduces the feature, with an in-app explanation shown before the system prompt:
microphone (voice), notifications, network (Phase 3, only in `:service:setup`), contacts and phone (calls and messages).
