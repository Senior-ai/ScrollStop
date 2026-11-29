# ScrollStop

A small Android app in the spirit of *one sec*, focused on the worst doom-scroll traps:
**Instagram Reels** and **YouTube Shorts**. When you start one, ScrollStop shows a short breathing
pause and asks whether you really want to scroll. Say no and it takes you out of the feed, and
you keep using the rest of the app (messages, search, subscriptions) as normal.

It can also guard whole apps (TikTok, Reddit, …) with the same pause.

<p>
  <img src="docs/screenshots/pause-breathing-dark.png" width="230" alt="The breathing pause: a countdown over a rising tide">
  <img src="docs/screenshots/pause-quiz-dark.png" width="230" alt="Quiz mode: What's the capital of Portugal? with four answers">
  <img src="docs/screenshots/pause-choice-dark.png" width="230" alt="The choice: Still want to scroll? with Take me out of Reels">
  <img src="docs/screenshots/main-dark.png" width="230" alt="The main screen with setup steps and Reels and Shorts switches">
</p>

## Install

### [Download ScrollStop.apk](https://github.com/Senior-ai/ScrollStop/releases/latest/download/ScrollStop.apk)

That link always gives you the newest version. Reading this on a computer? Scan the code with
your phone's camera:

<img src="docs/install-qr.svg" width="160" alt="QR code for the ScrollStop download link">

1. **Open the downloaded file.** If your browser asks, allow it to install unknown apps.
2. **If Android blocks the install** ("App blocked to protect your device"), it's because
   ScrollStop uses Accessibility and doesn't come from the Play Store. Turn these off just while
   you install, then turn them back on (ScrollStop stays installed):
   - Play Store → your profile picture → Play Protect → ⚙ → *Scan apps with Play Protect*
   - Samsung only: Settings → Security and privacy → *Auto Blocker*
3. **Open ScrollStop and follow its two setup steps.** First *Allow restricted settings*
   (App info → ⋮ → Allow restricted settings), then turn on *ScrollStop pause* in Accessibility.
   These apply to ScrollStop only.

**Updating:** tap the same download link and install over the old version. Your settings stay.
If you have a test build that was sent to you directly (1.0 to 1.5), uninstall it once first:
it was signed with a different key, so Android won't install over it.

**Is my download genuine?** Every release lists its checksum and signing certificate. See
[SECURITY.md](SECURITY.md#checking-an-apk-before-installing).

## What it does

- **Reels & Shorts guard** (on by default): pauses only the short-video feed, not the whole app.
  Choosing "No" gets you out of the feed: Back first, then Instagram's Home tab, then the
  phone's home screen if you're somehow still in it. The video behind the pause
  screen is paused while you decide.
- **Premium** ($2.99 a month on Google Play, or a licence key):
  - **Hide the Reels and Shorts buttons:** covers the button in Instagram's and YouTube's tab bar
    with a patch in the bar's colour, so it can't be tapped. Android doesn't let one app change
    another's screen, so covering is the closest thing to removing it. Reels or Shorts reached
    another way (a shared link, the feed) still get the pause.
  - **Daily limit:** how many times a day you can choose to watch each feed or app; after that
    the pause only offers "Take me out" until tomorrow.
  - **Strict hours:** time windows (say 23:00–07:00, or work hours on weekdays) when watching
    isn't offered at all.
  - **This week:** pauses, times you said no and minutes you chose to watch, day by day.
- **Breathing pause** before every guarded app (3–20 s, your choice).
- **Or a quiz instead:** answer a multiple-choice question before you can carry on. Topics:
  mental maths, world capitals, English vocabulary, science basics, or **your own decks** for
  anything you're studying. A wrong answer shows the right one and asks another.
- **Import decks** by pasting text, choosing a .txt/.csv file, or Share → ScrollStop from any app.
  One card per line, `question<TAB>answer` or `question - answer`, so these all work:
  - **Quizlet:** open a set → ⋯ → Export, copy, paste.
  - **Anki:** File → Export → *Notes in Plain Text*.
  - **Any chatbot:** "Make 40 flashcards about <topic>, one per line, as question - answer".

  A preview shows how many cards were found and which lines were skipped before anything is
  saved. ScrollStop still has no internet access: you bring the cards in.
- **Harder each time**: optionally +2 s of breathing for every repeat open of the same thing that
  day (up to 30 s), or one more quiz question every 3 repeat opens (up to 3).
- **Honest counter**: "You've tried to open Instagram 7 times today."
- **Time-boxed access**: if you do go in, you pick 1, 5 or 15 minutes.
- **Time's up**: when that time runs out while you're still in the app, ScrollStop steps in again.
- **Daily stats**: pauses today and how many times you walked away.

Everything stays on the phone. There is no network permission, account or tracking.

### How Reels/Shorts detection works

Inside Instagram and YouTube, ScrollStop checks the screen's layout for the full-screen Reels or
Shorts player by its view ID (for example `clips_viewer_view_pager` and `reel_recycler`). It
doesn't read any text. If an app update renames those views, the pause stops appearing for that
feed. Add the new ID to `ShortFormFeatures.kt` and rebuild. You can find it with Android Studio's
Layout Inspector, or with `adb shell uiautomator dump`.

- **Diagnostics** (in the footer of the main screen): a live status strip over other apps and an
  event log showing exactly what ScrollStop sees, with a Share report button. Use it to check
  Reels/Shorts detection on your phone.

## How it works

| Piece | File |
|---|---|
| Detects the foreground app, and the Reels/Shorts player inside Instagram/YouTube | `service/BlockerAccessibilityService.kt` |
| Which view IDs mark the Reels and Shorts players | `data/ShortFormFeatures.kt` |
| Pause, choice and time's-up screens (Jetpack Compose) | `ui/PauseScreen.kt` |
| Reels/Shorts pause drawn over the app; whole-app pause as its own screen | `ui/PauseOverlay.kt`, `ui/InterceptActivity.kt` |
| Setup screen: permission, stats, settings, app picker | `ui/MainActivity.kt` |
| Pure decision logic (unit tested) | `data/PauseRules.kt` |
| Quiz questions: generated maths, bundled topics, your own decks | `data/Quiz.kt` |
| Deck import: parsing pasted text, files and shares; saved decks | `data/DeckParser.kt`, `data/DeckStore.kt`, `ui/ImportActivity.kt` |
| Persisted settings, allowances and daily counters | `data/BlockerStore.kt` |

## Google Play

The `play` build sells Premium as a Google Play subscription and is what goes on the Play Store;
the `github` build is the APK from Releases, with Premium by licence key. Everything needed for
the store listing, and the step-by-step for Play Console, is in [docs/PLAY_STORE.md](docs/PLAY_STORE.md).

## Build

Requires JDK 17+ and the Android SDK (platform 35).

```bash
./gradlew testDebugUnitTest     # unit tests
./gradlew assembleGithubRelease # GitHub APK → app/build/outputs/apk/github/release/
./gradlew bundlePlayRelease     # Google Play bundle → app/build/outputs/bundle/playRelease/
```

Without a signing key, local release builds use the debug key, which is fine for testing on
your own phone.

**Releasing:** bump `versionName` (and `versionCode`) in `app/build.gradle.kts` and push to
`main`. GitHub Actions builds, tests and signs the APK and publishes it as a release, which the
download link above then serves. Signing needs the repository secrets described in
[SECURITY.md](SECURITY.md#your-signing-key).

## Safety

ScrollStop has **no internet permission and no other permissions**. It never reads text on
screen, and the only things it does are the steps that take you out of a feed after you say no.
The build fails if a permission is ever added. See
[SECURITY.md](SECURITY.md) for the full list and how to check a downloaded APK.

## Tips

- Some phones (Samsung, Xiaomi, Huawei…) stop background services aggressively. If the pause
  stops appearing, set ScrollStop's battery usage to **Unrestricted**.
- Prefer a computer? `adb install -r ScrollStop.apk` installs or updates without the Play
  Protect prompt (turn on Developer options → USB debugging first).

## Ideas for later

- More feeds: Facebook Reels, Snapchat Spotlight, YouTube's Shorts shelf on the home screen
- Daily hard limits ("max 3 opens of TikTok per day")
- Schedules (stronger pauses during work hours or after 23:00)
- Home-screen widget with today's stats
- Guarding specific websites in the browser

## Credits

Headlines and numbers use [Fraunces](https://github.com/undercasetype/Fraunces) by Undercase
Type, under the SIL Open Font License (see `third_party/fraunces/OFL.txt`).
