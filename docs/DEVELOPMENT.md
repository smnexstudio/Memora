# Developing Memora

Native Android app in Kotlin with Jetpack Compose. All data stays on the phone (SQLite); reminders are local notifications scheduled with AlarmManager.

## Setup

1. **JDK 17 or 21**, with `JAVA_HOME` pointing to it (Android Studio's bundled JDK works).
2. **Android SDK** with platform 36 and build tools. `local.properties` holds its path:
   ```
   sdk.dir=C\:\\Users\\<you>\\AppData\\Local\\Android\\Sdk
   ```
   Android Studio creates this file when you open the project.
3. Open the folder in **Android Studio**, or build from a terminal (below).

## Build and install

```bash
./gradlew assembleDebug          # Windows: gradlew.bat assembleDebug
./gradlew installDebug           # installs on the connected phone/emulator
./gradlew assembleRelease        # app/build/outputs/apk/release/app-release.apk
```

Debug builds are signed with `app/debug.keystore`, a **public** key kept in the repo. Release builds are **never** signed with it: `assembleRelease` fails unless the release key below is set. For a throwaway local test of the release variant (R8 shrinking, say), pass `-PallowDebugSigning=true`; never share that APK, because anyone can sign a replacement for it. To make your release key:

```bash
keytool -genkeypair -v -keystore memora.jks -alias memora -keyalg RSA -keysize 2048 -validity 10000
```

and set `MEMORA_KEYSTORE_FILE`, `MEMORA_KEYSTORE_PASSWORD`, `MEMORA_KEY_ALIAS` and `MEMORA_KEY_PASSWORD` in the environment. Keep that key safe: every future update must be signed with it.

## Releasing (GitHub Actions)

`.github/workflows/release.yml` builds the release APK and publishes it as a GitHub release with a SHA-256 checksum. Push a tag:

```bash
git tag v1.0.0 && git push origin v1.0.0
```

Before tagging, move the `## [Unreleased]` notes in `CHANGELOG.md` under a `## [1.0.1] - date` heading: the workflow uses that section as the release notes (or GitHub's generated notes if there isn't one). Then push the tag and approve the run when GitHub asks. To run **Release** from the Actions tab instead, pick a `v*` tag, not a branch, and give the version number. Only versions like 1.0.1 are accepted. The tag sets `versionName` (1.0.0) and `versionCode` (major×10000 + minor×100 + patch, so 1.0.0 is 10000), so each release installs over the last.

To sign with your own key, add these secrets to the `release` environment (Settings → Environments), not to the whole repository, so only an approved release from a `v*` tag can use them: `MEMORA_KEYSTORE_BASE64` (`base64 -w0 memora.jks`), `MEMORA_KEYSTORE_PASSWORD`, `MEMORA_KEY_ALIAS` and `MEMORA_KEY_PASSWORD`. Without them the release stops; it is never signed with the shared debug key. Local builds read the same `MEMORA_*` environment variables, and `-PversionName` / `-PversionCode`.

## Project layout

```
app/src/main/
  java/com/smnexstudio/memora/
    MainActivity.kt        Navigation, app lock, theme mode
    MemoraApp.kt           App start: database, templates, notification channel
    data/                  Models, Prefs, Repo (SQLite: events, history, notes, festivals, settings; backup JSON),
                           BackupCrypto (password-protected backups), Diagnostics
    logic/                 Dates & milestones, lunar dates, ready wishes, festivals, card designs
                           (Cards.kt, LetterCards.kt)
    reminders/             Alarm scheduling, notification + snooze + boot receivers, alarm screen and sound
    platform/              Contacts, sending via WhatsApp/SMS/email, card sharing, link guard, updates
    widget/                Home screen widget
    ui/                    Theme.kt (colours, type, shapes), Kabu.kt (mascot poses and speech bubble),
                           Components.kt and Parts.kt (shared cards, buttons, fields, chips, stamps, rows,
                           week strip, month grid, day sheet, ready wishes), TimeSheet.kt (clock face),
                           Icons.kt, Route.kt, State.kt
    ui/screens/            Tabs: Home, Calendar, People, Settings (with SettingsPages.kt). Also Search,
                           Edit, Event, Approve (send), Sent ("Off it goes"), Missed, Import, Festivals,
                           Reminder checks, Updates, Widget settings, and FirstRun (first launch)
  assets/templates.json    Ready wishes (formal / fun / family, English)
  res/                     Stamp logo and app icon, colours, themes, strings, file paths, widget layouts and drawables
  res/font/                Baloo 2, Mukta, Caveat, and the card fonts: Fraunces, Work Sans, JetBrains Mono, Great Vibes
branding/kabu/
  generate_kabu.mjs        Writes the ten Kabu SVGs and Android vectors
  kabu_*.svg               Source art for each pose
```

## First launch

With no events and no card name yet, `FirstRunScreen.kt` shows before Home and asks how to sign cards. Continue saves `Prefs.signature`; either button sets `Prefs.signatureAsked`, so it's asked once. Android's notification question comes right after it, so the two don't overlap. To see it again, clear the app's data.

## Theme, fonts and Kabu

- **Theme:** one look for light and dark in `ui/Theme.kt` (`LIGHT` and `DARK` palettes, event type colours, `Round` shapes, `DisplayFont`, `BodyFont`, `HandFont`, `ScriptFont`). Settings → Look → Theme stores `system`, `light` or `dark` in `Prefs.themeMode`. `MemoraTheme(dark)` supplies the palette to composables through `theme`.
- **Fonts:** Baloo 2 (`DisplayFont`, `baloo2_variable.ttf`) is for headings, names and numerals; Mukta (`BodyFont`, `mukta_medium.ttf`, `mukta_semibold.ttf`, `mukta_bold.ttf`) is for the rest of the interface; Caveat (`HandFont`, `caveat_medium.ttf`, `caveat_bold.ttf`) is for the words of a wish. Great Vibes (`ScriptFont`, `great_vibes.ttf`) is used for the letter card samples in the app. Card pictures also use Great Vibes, Fraunces (`fraunces_semibold.ttf`, `fraunces_extrabold_italic.ttf`), Work Sans (`work_sans_semibold.ttf`) and JetBrains Mono (`jetbrains_mono_variable.ttf`), loaded in `logic/Cards.kt`. All bundled fonts are under the SIL Open Font License; see `NOTICE`.
- **Kabu:** Kabu is the carrier pigeon mascot, with a red postal cap and a satchel. `branding/kabu/generate_kabu.mjs` draws all ten poses and writes both `branding/kabu/kabu_<pose>.svg` and `app/src/main/res/drawable/kabu_<pose>.xml`. Run `node branding/kabu/generate_kabu.mjs` from the project root after changing the script. `ui/Kabu.kt` has `KabuPose`, `Kabu(pose, height)` and `KabuSays` (Kabu with a speech bubble). An "other" event may be a funeral or a remembrance: use `KabuPose.calmFor(type)` for any pose that depends on an event, and `EventType.sends` for "wish" or "message".

## Cards

Card designs and shapes are in `logic/Cards.kt`:

- **Designs (`CardDesign`):** Party, Blush, Ribbons, Confetti and Marigold for birthdays; Love letter, Golden rings, Wildflower and Rangoli for anniversaries; Plain, Classic and In memory for other events; Big number for birthdays and anniversaries; Airmail for any event. `CardDesign.forType(type)` gives the designs offered for an event type, in order. `CardDesign.from(id)` falls back to Marigold.
- **Shapes (`CardShape`):** Square chat (1:1), two-sided card (front and back) and Status (9:16, for WhatsApp Status).
- **Drawing:** letter designs (`design.letter`) are drawn by `logic/LetterCards.kt`; the rest are drawn by `logic/Cards.kt`. `Cards.render` draws the picture in the chosen shape, and the preview in the app uses the same picture that gets sent. `CardContent` carries the headline, "to" line, number, message, signature, name, address, postmark and stamp colour.

## How reminders work

- Each event gets its 1–2 early reminders plus one on the day, at the reminder time from Settings or the event's own (`remind_at`). `remind_how` is the event's own notification/alarm/both, null for the choice in Settings; only the on-the-day reminder rings, set as an alarm clock during its last 24 hours. Each is a one-off exact alarm for its next date; when it fires, the next year's is scheduled.
- Milestones (18th, 21st, 25th, 50th… birthdays; 1st, 10th, 25th, 50th… anniversaries) get an extra reminder 2 weeks before.
- The on-the-day notification has WhatsApp, SMS and "Remind in 2h" buttons. Snooze works without opening the app.
- The Sunday digest lists the coming week's events, worked out when it fires. With the digest off, or nothing in the week, a summary of the next 30 days goes out instead once 3 weeks have passed since the last summary or since Memora was opened. A tap on it counts as using the app, which keeps Android from pausing it. This has no setting and isn't mentioned in the app.
- Alarms are rebuilt at app start, after any change, after a reboot and when the clock or time zone changes. Except after an edit, people reminders and festivals whose time passed meanwhile are sent then, as notifications, one per event and only if the day hasn't passed (`Reminders.worthSending`). Pending snoozes are stored in settings and set again.
- Messages can use `{name}`, `{first}`, `{age}` and `{ordinal}` ("25th"), filled in when you send.

## Sending

Choosing how to send first asks how the wish should reach the person (WhatsApp, email or SMS); "Always use this" remembers the answer per person, and the notification's WhatsApp/SMS buttons skip the question. WhatsApp and email can then send a card picture or text only; SMS is text only.

- Card pictures are drawn on the phone (`logic/Cards.kt` and `logic/LetterCards.kt`); see Cards above for designs and shapes. The preview is the same picture that gets sent.
- WhatsApp opens the person's chat with the picture and a caption (or asks for the chat when no number is saved). The Status shape opens WhatsApp's share list, where you choose My status; it can hide the age and use a shorter public line.
- Email attaches the picture and puts the wish in the body; text-only email and WhatsApp use the typed message.
- After Memora opens another app to send, the "Off it goes" screen (`SentScreen.kt`) marks the year sent and adds a history entry. "I didn't send it" removes that entry and puts back the previous last-sent year (`Repo.undoSent`).
- Pictures are shared through a FileProvider from the app's cache; "Save the picture to my gallery" puts a copy in Pictures/Memora.
- Settings → Cards and wishes → "Sign cards as" adds a dash and the name under card wishes.

## Lunar-date events

An event with a known year can follow the Hindu lunar calendar (Edit → "Follow the Hindu lunar date"). It then repeats on the same lunar month and tithi as the original date, so its Gregorian date moves each year; reminders, the calendar, the widget and ages all use that date. `logic/Lunar.kt` works it out on the phone: amanta months (as in Karnataka), the tithi running at 6 AM local time, and sun/moon positions from Meeus's low-precision formulas. Very rarely a date may differ by a day from a printed panchang. If the tithi is skipped that year, the next tithi's day is used; adhika (extra) months are skipped.

## Notes

Each person has a free-text "About" note on their page and a log of gift ideas, gifts given (saved with the year) and other notes, in the `person_notes` table. Both are included in backups.

## App lock

Turning on Settings → App lock and privacy → App lock asks for the phone's strong biometric or screen lock, and so does opening the app after that. There is no PIN of Memora's own (versions up to 1.1 had one; the upgrade deletes it). A phone without a screen lock can't turn it on, and if the screen lock is removed later Memora opens with a message rather than trapping the data. While the lock is on, Memora is hidden from screenshots and Recents, the lock screen sits in its own window above any open sheet, the widget hides details unless names are chosen for the locked state, and lock-screen notifications are made private. Leaving the app for under a minute (to send on WhatsApp, say) doesn't relock; that window is timed on the uptime clock.

Other apps can start the main screen (the launcher must), so screen links carry a per-install token (`platform/LinkGuard.kt`); links without it open the home screen only. Extras from other apps are dropped too, because Navigation would follow its own.

While a full-screen alarm rings, `AlarmActivity` keeps checking whether the phone is locked and hides the names while it is, unless the user allows names on the lock screen. With app lock on, the alarm never shows them.

## Backup

Settings → Backup and restore → Back up now saves a JSON file wherever you choose (Drive, Downloads…). Restore loads one and replaces everything on the phone. The format is the same as Memora 1.x, so older backups still restore. App lock isn't carried over. Backing up asks for an optional password (at least 8 characters); with one, the file is encrypted (AES-256-GCM, key from PBKDF2-SHA256) and restoring asks for it. Files over 5 MB are refused, and so are files with more than 20,000 events or any text over 100,000 characters. Entries with a bad or repeated id are left out, and reminder days Memora doesn't offer are dropped (`Repo.importJson`).

`res/xml/data_extraction_rules.xml` keeps Memora out of Android's cloud backup and phone-to-phone transfer, so a backup file is the only way to move to a new phone.

## Festivals

Settings → Festivals → Holiday calendars picks up to two calendars, e.g. a country and a religion (India by default; the list is `CALENDARS` in `logic/Festivals.kt`). Festivals come from Google Calendar's public holiday calendars (`logic/GoogleHolidays.kt`): the app downloads their iCal feeds (no account or API key) and stores this year's and next year's holidays in the `festival_dates` table. At app start and on the Festivals screen it downloads again if the table is empty, a year is missing, or the stored holidays are for other calendars. A failed or incomplete download is retried at most once an hour; "Try again", changing calendars and restoring a backup retry straight away. Downloads over 2 MB are refused. This and update checks are the app's only network use. No festivals or dates are hardcoded.

Each picked festival gets a reminder on the day, and optionally one a week before.

## Tests

```bash
./gradlew testDebugUnitTest    # all unit tests (app/src/test)
./gradlew lintDebug            # Android lint; must report no errors
```

The release workflow runs the unit tests before building.

## Testing tips

- Add an event dated today, then set the reminder time a minute or two ahead to see the notification.
- On Xiaomi, Oppo, Vivo, Realme and Samsung phones, set Memora's battery use to "Unrestricted", or reminders may arrive late.
