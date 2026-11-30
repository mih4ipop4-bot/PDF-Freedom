# PDF Freedom

Open-source Android PDF reader and editor. Licensed under Apache-2.0.

PDF Freedom is an offline-first Android project built with Kotlin and Jetpack Compose, with Romanian and English interface support.

## Current status

**Early development — not production-ready.** The first milestone establishes the Android app foundation and PDF viewing. Editing, annotations, signatures, page operations, security features, and automated tests are planned.

## Planned features

- PDF reader: multi-page navigation, zoom, search, bookmarks
- PDF annotations: highlight, notes, freehand drawing
- Editing workflows: add text and images, rearrange and remove pages
- Tools: merge, split, rotate, compress, export
- Signatures and password-protected document support
- Romanian and English localization
- Privacy-first, on-device document processing wherever feasible

## Tech stack

- Kotlin
- Jetpack Compose and Material 3
- Android PdfRenderer for initial rendering
- Minimum Android version planned: Android 8.0 (API 26)

## Build

Open the project in Android Studio with JDK 17 and Android SDK 35 installed, then sync Gradle and run the `app` configuration. Build instructions will be refined as the project matures.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). Please open an issue before large changes. New dependencies must have compatible licenses and be documented.

## License

Apache License 2.0. See [LICENSE](LICENSE).
