# Agarwal Gajak Inventory

Open index.html in a current browser or serve it over HTTPS. The single HTML file includes all styles, script and artwork. No server, sign-in or network is required for inventory operations. Use a consistent browser and URL. Browsers can restrict storage for local files or private windows. Android uses its own separate local storage.

Opening stock includes 7 categories, 18 items and 35 variants with 336 units weighing 234.28 kg. One 200g (3kg) unit counts as a 3 kg carton. Counts are integers from 0 through 9,999,999. Pack and carton weights use whole grams from 1 g through 1,000 kg.

- Swipe the category bar to reach **+ Category**. Pencil icons edit names or delete records. Use **+ Weight** to add sizes.
- Use **Data** to back up JSON before clearing storage, changing devices or uninstalling. A JSON restore replaces the entire inventory and language preference. Stock is local to each installation. Avoid simultaneous edits in multiple tabs.
- CSV uses UTF-8 with a BOM. Download the template for headers. Use both names and a quantity for each variant. Unit grams can be blank or must agree with the label. Total kg is recalculated. Matching uses trimmed case-insensitive English names and normalized weight labels. Merge overwrites matching counts and preserves existing names. Replace removes absent entries. Import files must be under 5 MB.
- Search and filters affect visible rows. Totals and Copy Summary cover the complete inventory. The report omits zero stock.
- The initial stock is embedded in the source. Keep repository visibility appropriate for this information.

## Android

Use Android 8+ with an updated Android System WebView. The Android wrapper uses the system document picker and requires no network or storage permissions. Build on Linux with JDK 17, zip, Android SDK Platform 35 and Build Tools 35.0.0. Set ANDROID_HOME, KEYSTORE (absolute path to your private single-key keystore) and KS_PASS (keystore and key password) in your environment. Run `bash android/build.sh`. The output is Agarwal-Gajak.apk. Keep signing credentials private and reuse the same key with a higher versionCode for updates.

## Checks

Install Python Playwright and Chromium, then run `python test_inventory.py`. The test serves the HTML through an intercepted request and uses a fresh browser profile. Before deployment, check the file picker, clipboard, persistence and Hindi input on the intended Android device.
