# Librum

Librum is a novel reader for Android 8.0 and later that works offline; only the optional page translation uses the network. Tap **Read** to open the first of three original short stories, or **Import** to pick your own books. You can install the [0.6.0 test APK](https://github.com/LT-SYAII/Librum/releases/tag/v0.6.0) over the signed 0.1.0 release to keep your library.

## Reading

- **EPUB:** Reads the package spine, uses EPUB 2/3 navigation labels, and displays local raster covers and illustrations. EPUB text reflows; publisher page layouts and DRM are not supported.
- **TXT:** Supports UTF-8 and BOM-marked UTF-16, Markdown headings, and common chapter headings. Long sections are split for on-device layout.
- **PDF:** Preserves the printed pages. Jump to a page, switch between fit width and double width, or save a page bookmark. Text selection and reflow are available for EPUB and TXT.

Imports are limited to 128 MB per file, or 8 MB for plain text. Importing the same file twice keeps one library entry and preserves its notes.

Tap the chapter title for contents and saved places. **Aa** controls reading flow, type size, typeface, line spacing, margins, justification, hyphenation, a font file of your own, brightness, and page color, including Sepia, Coffee, Forest, and AMOLED palettes. Long-press text to highlight it in one of three colors or attach a note. **Reading tools** adds auto-scroll with adjustable speed, focus on one paragraph, bold text, first-line indent, paragraph spacing, page-turn animation, tap-zone mapping, a background image with opacity, a sleep timer, and per-book settings. Settings can be saved and reapplied as named presets.

Long-press a passage and choose **Translate** to translate the page: its language is detected, and the text goes into your device's language unless you pick another. Choose Google Translate online or ML Kit on device (the first use of a language pair downloads its model). The translation sheet keeps a persistent cache, supports a personal glossary, saves words to the book journal, and can open a bilingual or translated reading view. **Reading tools** can auto-translate new chapters with a chosen engine and language pair; privacy settings let you download or remove offline language models.

Reading position is saved automatically, including when switching between scrolling and page turns; on a wide screen, pages can sit side by side. A resume panel shows the passage where you stopped. The book journal keeps free-form notes, characters, vocabulary saved from translation, and a session timeline, with optional spoiler protection in the journal and contents. Incognito reading pauses time tracking and position history while a book is open.


## Library and notebook

Tap a shelf tab to filter, or **+** to create a shelf. Smart shelves cover **Reading**, **Finished**, **Unopened**, and **Favorites**, and the sort menu also orders books by series. Tap a cover to read; hold it, or use **⋮** in list view, to move the book, change its status, mark it as a favorite or pin it, edit its metadata (series, genre, synopsis, rating), replace its cover, or move it to the private shelf. Search by title or author, narrow the results by reading status, or adjust cover width, author and progress labels, accent color, and overall appearance under **Library options** and **Library appearance**. On Android 12 or later the same menu lets you use your wallpaper colors.

Removing a book moves it to **Recently deleted** with its saved places, position, and history, where it can be restored or deleted permanently. **Sync a folder** connects a document-tree folder; Librum checks it when the app starts and adds new EPUB, PDF, and TXT files by content hash without duplicates or removing anything. The library can be backed up to a zip file and restored later, exported as a JSON catalog, or backed up daily to a chosen folder. WebDAV upload and download use Basic Auth with the password kept only for the session. A home-screen widget shows the book in progress. Backups include books, notes, positions, and reading history.

**Privacy and personalisation** adds a 4–8 digit app-lock PIN with fingerprint or face unlock on supported devices, incognito reading, a private shelf hidden from the main library, Pine/Moss/Clay app-icon choices, minimal navigation, and offline translation model management. Turning on the app lock protects Librum when it opens or returns from the background and guards the private shelf.

The **Notebook** holds bookmarks, highlights, and editable notes, with search, filters, sorting, Markdown and shareable quote cards, and export to Markdown, plain text, JSON, or PDF. Tap an entry to return to the passage. **Activity** shows foreground reading time by book, a seven-day chart, a daily streak, a four-week calendar, a 52-week heatmap, a daily goal with an optional reminder, a monthly challenge, personal records, reading insights, a reading wrapped summary, reading speed, a predicted finish date, and per-book statistics with session details. Tap a date to see how long you read.

## Build and run

The interface uses Jetpack Compose and Material 3. `MainActivity.kt` opens the library, notebook, activity dashboard, and reader in one navigation host. Phones use a bottom bar; wide windows use a navigation rail. The Compose screens use the same SQLite database, importers, and book files as 0.1.0.

Open the project in Android Studio, or set `ANDROID_HOME` to an SDK installation containing Android Platform 37 (Android 17) and Build Tools 36.0.0. With JDK 21:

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

The implementation, book jackets, launcher icon, and bundled stories were created for Librum.

## Credits

- [Kotlin](https://kotlinlang.org), [Jetpack Compose](https://developer.android.com/jetpack/compose), [Material 3](https://m3.material.io), and the AndroidX libraries by Google and the Kotlin contributors (Apache License 2.0).
- [Literata](https://github.com/googlefonts/literata) by the Literata Project Authors for titles and reading text (SIL Open Font License 1.1, see `licenses/Literata-OFL.txt`).
- [jsoup](https://jsoup.org) by Jonathan Hedley for HTML parsing (MIT License), used by the EPUB importer and the optional Google Translate page.
- [ML Kit Translation](https://developers.google.com/ml-kit/language/translation) by Google for on-device translation, subject to Google's ML Kit terms.
- Google Translate's mobile web page for the optional online translation, subject to Google's Terms of Service.
- [Robolectric](https://robolectric.org) (MIT License), [JUnit](https://junit.org) (Eclipse Public License 1.0), and [AndroidX Test](https://developer.android.com/training/testing) (Apache License 2.0) for the host tests.
- The Android platform's PDF renderer for displaying PDF pages.
- [Llunevie](https://github.com/Llunatics/Llunevie) for inspiring the choice of reader and collection features.

The bundled stories, cover art, and launcher icon are original to Librum.
