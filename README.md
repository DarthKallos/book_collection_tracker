# Shelfie: a book collection tracker for Android

Take a photo of a book cover and Shelfie looks the book up for you. You can then browse
your collection as a list or as a virtual bookshelf.

## Features
- **Add by barcode.** Scan the ISBN barcode on the back cover with the live scanner for an exact match.
- **Add by photo.** Take a picture of the cover or pick one from your gallery. The photo is
  read on the phone with Google ML Kit:
  - If an **ISBN barcode** is in the photo (back cover), Shelfie uses it for an exact match.
  - Otherwise it reads the **largest text on the cover** (usually the title and author)
    and searches **Google Books** and **Open Library**. You tap the right match from the results.
  - You can edit the search text, retake the photo, or add the book by hand.
  - Nothing is added until you review the details and tap **Save**. If you try to leave first,
    the app warns you that the book won't be saved.
- **Three views:** a list with section headers, a wooden bookshelf with the covers facing out,
  and **Spine mode**, where books stand spine-out like a real shelf. Each spine shows as much of
  the title as fits plus the author, takes its color from the cover, and is thicker for longer books.
- **Settings:** books per shelf (3–6), automatic Title Case for titles, trimming white borders
  from covers, exporting lists (CSV file or shared text), and an About section with the version
  and an update check.
- **Sort** by Title (ignores "The/A/An"), Author (by last name), Series (in reading order),
  or **Custom** (drag the ≡ handles in list view; the bookshelf follows the same order).
- **Status** for each book: **Unread**, **Read**, **For Trade**, **Wanted**
  - Filter chips at the top show how many books have each status
  - Change a status by tapping the pill in list view, long-pressing a book on the shelf, or on the detail screen
  - On the shelf, books you've read get a green check and books for trade get a "FOR TRADE" band.
    Wanted books (ones you don't own yet) appear faded with a blue "WANTED" band.
- **Detail screen:** edit the title, authors, series and number, ISBN, publisher and notes.
  Changes are saved when you tap **Save**,
  and the app warns you before you leave with unsaved changes.
- **Cover picker:** tap the cover on the book page to see other editions' covers from Google Books
  and Open Library, your own photo, or take a new photo, then pick the one that matches your copy.
- **Series picker:** the Series field lists the series already on your shelf, so you can pick one
  instead of typing it. Picking a series fills in the next number if the # field is empty.
- Search your collection by title, author, series or ISBN.
- Everything is stored on the phone in a Room (SQLite) database. You don't need an account.

## Running it
1. Install **Android Studio** (Ladybug 2024.2 or newer).
2. **File → Open** and select the `Shelfie` folder. Let Gradle sync; the first sync downloads the dependencies.
3. Plug in a phone with USB debugging on, or start an emulator, then press **Run ▶**.
   - In the emulator, "Take photo" uses the virtual camera. "Choose from gallery" is easier
     for testing: drag a cover image onto the emulator first.

Requires Android 8.0 (API 26) or newer with Google Play services. The cover reader is
downloaded through Play services when the app is installed, so the first scan may need a
minute and an internet connection.

## Tips for good scans
- Fill the frame with the cover, straight on, in good light.
- The barcode on the back always gives an exact match.
- Books often come out as several editions. Pick the one with the cover you own.

## Project layout
```
app/src/main/java/com/example/shelfie/
├── MainActivity.kt          navigation between screens
├── data/                    Room database: Book entity, DAO, ReadStatus
├── lookup/
│   ├── CoverScanner.kt      ML Kit: barcode + text recognition
│   └── BookLookup.kt        Google Books + Open Library, series detection
└── ui/
    ├── LibraryScreen.kt     top bar, sort menu, view toggle, status filters
    ├── BookListView.kt      grouped list + drag-to-reorder custom order
    ├── BookshelfView.kt     the virtual bookshelf
    ├── ScanScreen.kt        camera / gallery / search, pick a match
    ├── BookDetailScreen.kt  edit a book, change status, delete
    ├── Sorting.kt           sort rules and group labels
    └── *ViewModel.kt
```

## Notes
- **Google Books quota:** anonymous requests are rate-limited. If lookups start failing for
  heavy use, create a free API key in Google Cloud Console and paste it into
  `GOOGLE_BOOKS_API_KEY` in `lookup/BookLookup.kt`.
- **Series:** book APIs rarely include series data. Shelfie works it out from titles such as
  "(The Stormlight Archive, #1)" or "Book 2 of the Expanse". Anything it misses can be filled in
  on the detail screen.

## Update checks
Each time the app opens, it asks GitHub for the latest release of this repository
(set in `gradle.properties` as `shelfie.githubRepo=owner/name`). If that release is newer
than the installed version, the app offers to download its APK. The check doesn't
sign in or send any data, and it does nothing if you're offline.

## Publishing updates
Releases are built by GitHub Actions (`.github/workflows/release.yml`) when you push a version tag.

**One-time setup:** create a signing key and keep it safe. Android only installs an update
if it's signed with the same key as the installed app.
```bash
keytool -genkeypair -v -keystore shelfie-release.jks -alias shelfie \
  -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 shelfie-release.jks   # on macOS: base64 -i shelfie-release.jks
```
In the repo, go to **Settings → Secrets and variables → Actions** and add:
`SHELFIE_KEYSTORE_BASE64` (the base64 output), `SHELFIE_KEYSTORE_PASSWORD`,
`SHELFIE_KEY_ALIAS` (`shelfie`) and `SHELFIE_KEY_PASSWORD`.

**Each release:** on GitHub, open the **Actions** tab, choose **Release**, click **Run workflow**,
and enter the new version number (e.g. `1.1.0`). Or from a terminal:
```bash
git tag v1.1.0
git push origin v1.1.0
```
A few minutes later the release appears with `Shelfie-1.1.0.apk` attached. Installed copies
see it the next time they open.

Install the APK from a release rather than a build run from Android Studio.
Android Studio signs with a different (debug) key, so a release can't update that copy.
