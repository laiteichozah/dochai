# Dochai Phase 1 keeps R8's defaults. Hilt, Room, Compose and kotlinx.serialization ship their own consumer rules.
# The intent registry and locale JSON are read as Java resources by name (dochai/registry, dochai/locales);
# resource names are not minified, so no extra rule is needed. Verify with the release smoke test before shipping.
