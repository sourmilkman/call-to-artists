# Call to Artists

Personal Android app that tracks UK open calls for artists, plus US miniature exhibitions: deadlines, hand-in days, private views and fees. It adds dates to your calendar with reminders and shows a countdown widget on the home screen.

**Build:** v0.5.0 (build 7, 2026-12-02) is shown on the Settings screen.

## What it does

| Feature | How |
|---|---|
| Society and prize watch-list | Seeded with checked dates: NPG Portrait Award, Hilliard, Pastel Society, RBA, RI, RMS, plus RP, RA, Jackson's and RP Drawing as "expected". Unknown fields are left blank, never guessed. |
| US miniature exhibitions | Open shows only: MPSGS (Washington DC) and MASF (Florida) with confirmed dates; Seaside Art Gallery (NC) and MonDak (MT) on the watch-list. Members-only shows (Cider Painters of America, California Art Club) are left out. Filter with the **USA** chip; US times show in ET and go into your calendar in UK time. |
| Browse exhibitions | Tick-box catalogue (Calls → Browse exhibitions, or Settings). Tick a society or prize to include it in your list, untick to hide it — notes and statuses are kept. Covers Mall Galleries societies (Pastel, RBA, RI, ROI, NEAC, RSMA, SWLA, SGFA, SWA, SBA, Discerning Eye, Hesketh Hubbard), RWS Open, SSA, VAS, RWA, RCA, RE IOPE and the US miniature shows. Not included: RBSA Annual (members only); Lynn Painter-Stainers (official site couldn't be verified). |
| New calls | Reads the Artquest opportunities page on the phone (native HTTP, no server). Rechecks every 12 h when opened, and a daily background check sends a notification when new listings appear. |
| Other sites | Share a page from Chrome or email into the app (Share → Call to Artists). Dates in the text are detected for you to confirm. CuratorSpace and a-n are not scraped, because of their terms and the a-n members-only paywall. |
| Calendar | Writes directly to the Samsung or Google calendar you choose, with reminders 28, 7 and 1 days before (editable). A Google calendar shows in both apps. |
| Sunday summary | A notification every Sunday (default 09:00, set in Settings) listing every selected call's upcoming dates with days remaining, split into This week / Coming up, plus watch-list calls awaiting dates. Built on the phone when it fires, so counts are current even if the app hasn't been opened; re-armed after a restart. Tap it for the full list. Settings has Preview and Test. |
| Widget | Home-screen countdown to the next deadline, followed by the one after it. |
| Tracker | Interested → Preparing → Submitted → Pre-selected → Selected / Not selected → Delivered → Sold / Collected. |
| Artwork & sales | Per call: list each artwork and its sale price. The app deducts the commission (pre-filled where the prospectus states it: RMS 40%, MPSGS 40%, MASF 35%; editable), with optional VAT on commission, and shows what you receive. Tick **Sold** to count it as received. US shows use $. |
| Ledger | Per year: fees, costs, "If sold" (your share if every listed work sells) and "Received" (sold works + other income), with net so far and net if all sell. |
| Backup | Export or import a JSON backup through the Android share sheet. |

Each call carries a confidence label:
- **Confirmed:** taken from the organiser's site.
- **Listed:** taken from an aggregator. Check it on the organiser's site before you enter.
- **Expected:** this year's dates haven't been announced yet.

## Get the APK

**Option A: phone download (easiest)**
On the phone, open https://github.com/sourmilkman/call-to-artists/releases/latest and tap the `call-to-artists-vX.Y.Z.apk` file.

**Option A2: build artifacts**
Every push to `main` builds a debug APK. Go to **Actions → Build Android APK → latest run → Artifacts**, download the zip and unzip it. Install `app-debug.apk` on the phone; you'll need to allow installs from your browser or file manager.

**Option B: Android Studio (Windows)**
```
git clone https://github.com/sourmilkman/call-to-artists
cd call-to-artists
npm install
npx cap sync android
npx cap open android
```
Then click **Run ▶** with the S21 connected over USB (USB debugging on).

## Editing

- The app UI is the single file `www/index.html`. Run `npx cap sync android` after any change.
- Native code is in `android/app/src/main/java/uk/co/ateliermulliner/calltoartists/`:
  - `CtaNativePlugin.java`: calendar, widget data, share intake, export
  - `DeadlineWidget.java`: the home-screen widget
  - `RefreshWorker.java`: the daily Artquest check
- When you bump the version, change `BUILD` in `index.html` and `versionName`/`versionCode` in `android/app/build.gradle` together.

## Known limits

- If Artquest changes its page layout, the reader can stop finding listings. Settings shows a warning when that happens.
- Calendar events already added stay in your calendar if you edit or delete the call in the app.
- Every build is signed with the same key (`android/app/cta-release.keystore`), so new APKs install over old ones. Don't replace that file, or Android will refuse the update. v0.3.0 and earlier used throwaway keys: uninstall those once before installing v0.3.1.
