# Third-party licenses

## Fonts (bundled, SIL Open Font License 1.1)
Full texts in `licenses/`. The OFL requires the license to travel with the fonts; they are subsets of the originals.

| Font | Use | License file |
|---|---|---|
| Inter | body and UI text | `licenses/OFL-Inter.txt` |
| Cinzel | wordmark | `licenses/OFL-Cinzel.txt` |
| Cormorant Garamond | greeting and large values | `licenses/OFL-CormorantGaramond.txt` |

## Libraries (Apache License 2.0 unless noted)
AndroidX (Activity, Core, Core SplashScreen, Lifecycle, Navigation, Room, DataStore, Hilt integration), Jetpack Compose and Material 3,
Dagger/Hilt, Kotlin standard library, kotlinx.coroutines, kotlinx.serialization.

Test only (not shipped): JUnit 4 (EPL 1.0), Robolectric (MIT), Turbine (Apache 2.0), AndroidX Test (Apache 2.0).

Run `./gradlew :app:dependencies --configuration releaseRuntimeClasspath` for the exact list. A generated license report is not part of Phase 1.
