# Librum

Librum is a local-first novel reader for Android 8.0 and later. Tap **Start reading** to open one of three original short stories, or **Import** to add books from the Android document picker. No account or internet permission is required.

## Reading

- **EPUB:** Reads the package spine, uses EPUB 2/3 navigation labels, and displays local raster covers and illustrations. EPUB text reflows; publisher page layouts and DRM are not supported.
- **TXT:** Supports UTF-8 and BOM-marked UTF-16, Markdown headings, and common chapter headings. Long sections are split for on-device layout.
- **PDF:** Preserves the printed pages. Jump to a page, switch between fit width and double width, or save a page bookmark. Text selection and reflow are available for EPUB and TXT.

Imports are limited to 128 MB per file, or 8 MB for plain text. Importing the same file twice keeps one library entry and preserves its notes.

Tap the chapter title for contents and saved places. **Aa** controls reading flow, type size, typeface, line spacing, and page color. Long-press text to highlight or attach a note. Reading position is saved automatically, including when switching between scrolling and page turns.

## Library and notebook

Choose **All books ▾** to filter by shelf or create one. Each book’s **⋮** menu lets you move it, change its reading status, or remove it. The library also has title/author search, status filters, sorting, and cover or list views.

The notebook holds bookmarks, highlights, and editable notes; tap one to return to its passage. The activity tab shows foreground reading time, a daily streak, a four-week calendar, and time by book. Removing a book also removes its saved places and activity. The original document is never modified.

## Build and run

Open the project in Android Studio, or set `ANDROID_HOME` to an SDK installation containing Android Platform 36 and Build Tools 36.0.0. With JDK 21:

```sh
./gradlew assembleDebug testDebugUnitTest
```

The installable APK is `app/build/outputs/apk/debug/app-debug.apk`. With an attached Android device, install it with `adb install -r app/build/outputs/apk/debug/app-debug.apk`.

`testDebugUnitTest` runs parser, persistence, and reader UI checks on the host. `./gradlew connectedDebugAndroidTest` runs the PDF rendering check using the Android PDF engine on a connected device or emulator.

## Release builds

`./gradlew assembleRelease` shrinks the app with R8 and signs the APK when it finds a signing folder. Point `LIBRUM_SIGNING_DIR` at one, or leave it unset to use `~/.librum-signing`, which holds `librum-release.p12` and `password.txt`. Without it the build still succeeds but leaves the APK unsigned, so it cannot be installed.

Keep a backup of that folder. Android only installs an update over an existing app when both are signed with the same key, and the password cannot be recovered from the key store. To create a new key in a fresh folder:

```sh
keytool -genkeypair -keystore ~/.librum-signing/librum-release.p12 -storetype PKCS12 -alias librum -keyalg RSA -keysize 2048 -validity 10950
```

The signed APK is `app/build/outputs/apk/release/app-release.apk`. `app/build/outputs/mapping/release/mapping.txt` translates the obfuscated names in that build back to source, which you need to read a crash stack trace from a release build. Keep it with the release it belongs to.

The implementation, book jackets, launcher icon, and bundled stories were created for Librum. [Llunevie](https://github.com/Llunatics/Llunevie) inspired the choice of reader and collection features.
