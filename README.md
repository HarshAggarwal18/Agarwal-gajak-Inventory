# Agarwal Gajak Inventory 2.3

A native Kotlin app for Android 8 or later and a standalone browser edition in index.html. Both run offline and store stock separately on each device. The bundle editor, PNG report, sales and activity history are Android features. Use Android JSON backups to retain sales and carry history. Resolve pending weights before moving files to the older browser edition.

## Android release

[Download the signed APK from GitHub Releases](https://github.com/HarshAggarwal18/Agarwal-gajak-Inventory/releases/tag/v2.3)

Version 2.3 updates versions 2.0 through 2.2 in place. Back up through **Data** before installing and keep the existing app installed. The Android app has four tabs.

- **Stock** shows the daily overview, previous day, search, filters and quantity controls. Tap Stock again to return to the totals.
- **Categories** shows counts and weights by category. Tap a name to open the group, **+** to add a product there or the pencil to edit the group. Use an item's pencil to change its category.
- **Weights** manages reusable tags. Removing a shortcut keeps existing stock and variants intact.
- **Data** provides imports, exports, backups and a confirmed reset for the selected date.

<p><img src="docs/stock.png" width="290" alt="English stock screen"> <img src="docs/hindi.png" width="290" alt="Hindi stock screen"></p>

## Morning counts, sales and closing stock

- Start with an empty day or tap **Carry over** when the previous date has stock. This adds the remaining units to current counts, keeping the previous date intact. Review the preview before confirming. Skip it if the opening count already includes that stock. The transfer is a one-time snapshot. Later edits to yesterday do not resync.
- Enter opening counts, replenishment and corrections using the normal quantity controls. They do not create sales or reductions.
- Tap **Add sale** and enter units for each sold size. Search in either language. Review shows before and after quantities, with no invoice or payment step.
- Use **Reduce stock** for non-sale deductions. To reconcile with a physical count, select **Enter remaining counts instead**. Enter zero for sold-out items and leave unaffected rows blank. Recorded sales are already deducted.
- Tap the green **Activity** panel to see entries for the selected date. Undo is limited to the latest entry and checks that its affected counts and sizes still match.
- Reset or Replace day clears that day's activity. Merge updates counts without logging a sale. JSON backups retain daily activity. CSV remains a snapshot of remaining stock.

<p><img src="docs/sale.png" width="270" alt="Add a sale"> <img src="docs/activity.png" width="270" alt="Stock activity"></p>

## Bundles and day images

Each Android product has **+ Bundle**. Enter the retail pack (such as 200g) and whole bundle weight (such as 5kg). Each unit on the bundle row then adds 5 kg. Blank bundle weights appear as (?) and count toward units only. Total weight shows a pending warning until those counts have a weight. Tap the badge to complete or correct the size. Tap the pack name to convert an existing count that represents bundles.

The initial defaults add zero-count 5 kg bundles for five Khasta products and 4 kg for Punjabi. Existing quantities remain on their original rows. A correction applies to the selected day by default. Check **Apply to all dates** to update the default catalog and matching saved products. A saved date matches by product ID or by English category and product. The app matches a size by ID or original label and preserves that date's count. Two occupied rows cannot be combined by a correction. Back up before applying across dates.

**Save day summary as PNG** uses the selected day and language. The report groups Khasta, Kadaka and Other, lists zero stock by product and low stock by variant, and sorts low counts first. The threshold starts at six units.

## Daily stock

- The date picker, arrows and Today switch the working date. Check this date before entering stock or importing a file.
- A new date starts at zero with seven categories, 18 items and 41 weights on Android or your latest edited catalog. The catalog contains no counts. Saved days keep their own copies. A date you only view has no saved entry.
- Previous day shows the calendar day immediately before the selected date. Tap it for the bilingual report. Copy summary copies the selected date for WhatsApp.
- Data → Reset day to zero asks for confirmation, then resets counts on that date. Products and weights remain.
- Use Weights → New weight tag to save reusable weights across dates. Custom weights entered on items also become tags. One 200g (3kg) unit counts as a 3 kg carton.
- Choose + Add item. An active category is preselected. Pencil buttons edit names and remove records. + Weight adds sizes.

## Import and backup

Before updating version 1, use Data to export a JSON backup if you want to keep any edits. Version 2 uses new storage. Select the correct day and choose Data → Restore JSON for an older single-stock backup, or Data → Import CSV for your stock file. Version 2 JSON backups include all dates, catalog and custom tags. Restoring one replaces all saved dates after confirmation.

CSV uses UTF-8 with a BOM. Download a sample for the eight headers. Total kg is recalculated from label and count. Merge updates quantities matched by English category, English item and normalized label. Replace changes the selected date. Both update the default catalog for unsaved dates. Export backups regularly, especially before clearing app data or uninstalling.

## Native build

The Android app uses native views, app-private preferences and Android's document picker. It has no WebView, backend or network permission. Source is in android/MainActivity.kt and android/Inventory.kt.

On Linux use JDK 17 or 21, Kotlin 1.9.24, zip, Android SDK Platform 35 and Build Tools 35.0.0. Set ANDROID_HOME and KOTLIN_HOME to the respective installations. Set KEYSTORE to an absolute path for a private single-key keystore, and KS_PASS to its password (same for the key). Run `bash android/build.sh`. Output is Agarwal-Gajak.apk. Keep signing credentials outside Git. Updates need a higher version code and the same key.

## Verification

Run the Kotlin inventory checks from the repository root with a local org.json JSON-java jar in JSON_JAR. Optionally pass the original 336-unit CSV as the final argument to the second command to verify the totals.

```sh
kotlinc android/Inventory.kt android/Bundles.kt android/Movements.kt android/test/InventoryTest.kt -cp "$JSON_JAR" -d build.tests.jar
kotlin -cp "build.tests.jar:$JSON_JAR" InventoryTestKt
```

For the browser edition install Python Playwright and Chromium and run `python test_inventory.py`. The test uses an intercepted localhost request in a fresh browser profile. Test installation, document selection, persistence and clipboard on the intended Android device before relying on it for stock entry.
