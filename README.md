# King’s Parser 1.2
Kings parser helps to find Bible verses in other traditions.

A standalone Android 8.0+ app. No server, model, analytics, network or all-files access. The phone’s system picker can show external providers. Choose local files for fully offline use.

## First use

1. Install the owner-signed APK when available (see [migration and signing](SIGNING.md)) and open King’s Parser. Select **Choose input file** and pick a local Russian document. Try one of the three files named example in tests.
2. Tap **Search**. The app creates Documents/king's parser automatically on the first successful export. On Android 8–9, grant storage permission when Search requests it. On Android 10 and newer the app creates a MediaStore Files entry with the Documents relative path and needs no storage prompt. No output picker is used.
3. On success the terminal shows the actual saved name under `/sdcard/Documents/king's parser/`. Scroll the terminal for warnings. An export contains only English KJV references and verses, UTF-8. Each run creates a separate file. Identical destinations appear once in first-occurrence order.
4. Scroll Manage outputs, tap a filename to open it in a text viewer, or use its share or delete icon. Sharing opens Android’s chooser. Deletion requires confirmation. Only files recorded by this installation are listed. Clearing app data, uninstalling or renaming files externally can lose that association. Public files remain in Documents after uninstall.

## Input and scope

Russian book names and abbreviations in assets/books.txt, Arabic chapter and verse numbers with a colon, same-chapter ranges and comma-separated verse lists. Repeat the book and chapter for a new chapter. A comma before a numbered book starts a new reference, as in Ин. 3:16, 1 Ин. 4:8. Examples include Ин. 3:16, Пс. 22:1–3, 1 Кор. 13:4-7 and Рим 8:28,31. This version does not identify quotations, paraphrases, footnotes or unspecified allusions. Unsupported syntax can be missed. Check warnings and compare with the original before relying on an export.

TXT supports UTF-8, BOM-marked UTF-16 and a Windows-1251 fallback. DOCX reads body XML including split runs. DOC supports a subset of Word 97–2003 compound files with 512-byte sectors, standard FAT, Unicode or Windows-1251 pieces. Convert encrypted, older, unusually large or incompatible files to unencrypted DOCX or UTF-8 TXT. Limits include 8 MiB input, 8 MiB cumulative DOCX expansion through the body, 1.5 million input characters, 10,000 expanded references and 4 million output characters. The terminal shows the first 100 warnings and the total skipped. Keep the app open during a search.

## Data

See assets/Sources.txt and the three MIT notices. The shipped tables are sufficient for building offline. The app checks 31,350 Russian rows across the 66 shared books against 30,916 conservative mapping entries and a 31,102-verse English corpus. A mapping is not a claim of manual comparison for every verse. SIL numbering rules are applied to both corpora through common original identifiers. Titles without numbered English equivalents, ambiguous splits and merges, and chapters whose counts disagree with the tables are skipped for review. Count exclusions include RST Joshua 24, Proverbs 4/13/18, Daniel 3/13/14, Psalm 151, and English Revelation 12. In 3 John, verses 1–13 were checked against both texts and align. RST 14–15 are skipped because KJV 14 combines them. For example, Пс. 50:1 is skipped and Пс. 50:3 resolves to Psalm 51:1. Source and target keys remain on Engine.Hit during processing. Parser, Corpus and Versification are separate interfaces.

To regenerate optionally, obtain the three archives/files listed in upstream.sha256 in one folder. Use the raw Scrollmapper JSON, Arul John GitHub master ZIP saved as kj.zip, and PyPI sil-machine wheel. Check hashes before use. Unzip kj.zip there, retain the two supplied VRS files from the wheel’s machine/scripture directory, then run `python3 generate.py /path/to/folder` from this project. A moving upstream branch may have changed. The generated tables in this source bundle are the build inputs.

## Build and verification

Linux, Bash, zip, JDK 21, Android SDK Platform 35 and Build Tools 35.0.0. Set ANDROID_HOME to the SDK root. BUILD_TOOLS and ANDROID_JAR can override the standard paths.

    ./test.sh
    ./build.sh
    ./flow.sh

The core test needs only Java. The build uses javac, D8, AAPT2, zipalign and apksigner directly. It creates KingsParser-unsigned.apk for verification. See [owner signing](SIGNING.md) for the separate signing step.

The optional flow test additionally needs Python 3, curl, sha256sum and about 650 MiB of Maven/Android test dependencies downloaded on first use into .robo. Set ROBO_DEPS for an existing cache. The test uses Robolectric 4.14.1 at API 28 and 34 with packaged resources and a simulated MediaStore provider. It runs the Java activity on the host. It cannot establish APK installation, real device appearance, OEM picker behavior, actual grant retention across reboot, or receipt in an external app.

For a phone check, enable airplane mode and follow First use. Check no folder picker opens. On Android 8–9 deny storage once and retry. Check John 3:16, Psalm 23:1, Psalm 51:1 and Psalm 10:1 in order. Search again, force stop and reopen. Check both files remain and open. Try the share chooser without sending anything, cancel deletion once and then confirm deletion of one sample. Check the destination in the system Files app.
