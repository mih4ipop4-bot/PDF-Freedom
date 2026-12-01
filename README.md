# PDF Freedom

Open-source Android PDF reader and editor. Licensed under Apache-2.0.

PDF Freedom is an offline-first Android project built with Kotlin and Jetpack Compose, with Romanian and English interface support.

## Current status

**Early development — not production-ready.** The latest GitHub Actions run successfully completed the unit tests and debug APK build. This confirms CI compilation and the current unit-test suite, but the app has not yet been validated on a physical Android device. The app currently includes PDF picking, page rendering, previous/next page navigation, pinch-to-zoom, a book-style page transition, persistent page bookmarks, last-reading-position restoration, a scrollable page-thumbnail strip, text search, an on-device OCR fallback for scanned pages, persistent per-page reading notes, and freehand drawing overlays saved per page with single-stroke undo, clear-all, four pen colors, three thickness settings, saved translucent area highlights, and export of drawings, highlights, plus page notes into a separate annotated PDF copy. Unit tests cover annotation persistence codecs, including invalid and reversed highlight geometry. Further editing tools, precise text selection/highlighting, signatures, page operations, security features, and broader automated tests remain planned.

## Implemented

- Open PDF files using the Android document picker
- Render PDF pages with Android PdfRenderer
- Navigate between pages using controls or a horizontally scrollable thumbnail strip
- Pinch-to-zoom (1x–5x) and reset zoom
- Full-screen PDF reader with a compact overlay toolbar and horizontal page-swipe navigation
- Liquid Glass-inspired translucent reader controls and rounded teal visual styling
- Standard and Book reading modes
- Animated directional page-turn transition in Book mode
- Swipe left/right to turn pages in Book mode (when zoom is at 100%)
- Add/remove page bookmarks and jump between bookmarked pages (persisted per PDF across app restarts)
- Restore the last opened PDF and reading page when its persisted document permission is still available
- On-device OCR fallback for scanned PDF pages when embedded-text search finds no matches
- Write and save a private reading note for each PDF page; notes persist locally across app restarts
- Draw freehand with a finger or stylus over a page; strokes are stored locally per PDF and page, with undo for the latest stroke, clear-all, four selectable colors, and three selectable stroke thicknesses
- Drag over page regions to add translucent yellow highlights; highlights persist per PDF page and can be undone individually or cleared from the current page
- Export a new PDF copy with vector drawing strokes, yellow highlight annotations, and per-page sticky-note annotations; the original PDF is left unchanged
- Romanian and English interface toggle

## Planned features

- Improve OCR language selection and progress reporting
- Expand automated export tests to verify vector drawings, highlight annotations, and page-note annotations
- Add physical-device validation across Android versions and document providers
- Add automated tests for PDF rendering, search, OCR, and bookmarks
- More realistic page-curl animation with a curved paper edge
- Select individual text spans for precise text highlighting and richer PDF annotation editing
- Editing workflows: add text and images, rearrange and remove pages
- Tools: merge, split, rotate, compress, export
- Signatures and password-protected document support
- Privacy-first, on-device document processing wherever feasible

## Tech stack

- Kotlin
- Jetpack Compose and Material 3
- Android PdfRenderer for page rendering
- Minimum Android version planned: Android 8.0 (API 26)

## Build

Open the project in Android Studio with JDK 17 and Android SDK 35 installed, sync Gradle, then run the `app` configuration. GitHub Actions also runs unit tests and builds a debug APK on pushes and pull requests to `main`; the APK is uploaded as a workflow artifact for 14 days.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). Please open an issue before large changes. New dependencies must have compatible licenses and be documented.

## License

Apache License 2.0. See [LICENSE](LICENSE).
