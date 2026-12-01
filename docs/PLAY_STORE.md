# Publishing ScrollStop on Google Play

Everything the code needs is done: the `play` build uses Google Play Billing for Premium, shows
Google's required Accessibility disclosure, targets Android 16 (API 36) and links the privacy
policy. This page is the Play Console side, in order, with the answers to Google's forms.

Store listing files are in [`fastlane/metadata/android/en-US`](../fastlane/metadata/android/en-US):
title, short and full description, icon, feature graphic and phone screenshots.

---

## 1. Developer account (one time)

1. Sign up at [play.google.com/console](https://play.google.com/console) as a **personal**
   account: $25 one-time fee, plus identity verification (this can take a few days).
2. **New personal accounts must run a closed test before going public:** at least 12 testers
   opted in for 14 days in a row. Plan for that (step 8).
3. To sell Premium you also need a **payments profile** (Play Console → Settings → Payments
   profile), including tax details.

## Website

Organization accounts need a website, and the listing needs a privacy policy URL. The site in
[`site/`](../site) (home, support, privacy, terms) is published to GitHub Pages:

- **Turn it on once:** GitHub → ScrollStop → Settings → Pages → Source: **GitHub Actions**, then
  Actions → Website → Run workflow.
- **Website:** `https://senior-ai.github.io/ScrollStop/`
- **Privacy policy:** `https://senior-ai.github.io/ScrollStop/privacy.html`
- **Support / cancelling:** `https://senior-ai.github.io/ScrollStop/support.html`
- **Terms of use:** `https://senior-ai.github.io/ScrollStop/terms.html`

Edit the pages in `tools/build_site.py` and run `python3 tools/build_site.py`; pushing to `main`
republishes. A custom domain (e.g. scrollstop.app) can be added under Settings → Pages.

Not needed for ScrollStop: an account-deletion URL (Google requires one only for apps with user
accounts) or an unsubscribe page (Google Play handles cancelling; the site explains how).

## 2. Create the app

Play Console → **Create app**:

| Field | Answer |
|---|---|
| App name | ScrollStop: Pause the Scroll |
| Default language | English (United States) |
| App or game | App |
| Free or paid | Free (Premium is an in-app subscription) |

## 3. App signing

Choose **Play App Signing** and let Google generate and keep the app signing key. Use
`scrollstop-release.jks` (the same key GitHub Actions uses) as the **upload key**.

The Play version is then signed with Google's key and the GitHub version with ours, so Android
can't update one with the other. Anyone switching between them uninstalls once.

## 4. Upload a build

You need a signed Android App Bundle (`.aab`):

- **From GitHub:** in a GitHub Actions run that published a release (it ran with the signing
  secrets), download the artifact **ScrollStop-play-&lt;version&gt;** and unzip it. Don't upload
  artifacts named `-unsigned-test`.
- **Or locally:** `./gradlew bundlePlayRelease` with `keystore.properties` in place, which
  writes `app/build/outputs/bundle/playRelease/app-play-release.aab`.

Upload it to **Testing → Internal testing** first. Internal testing has no 12-tester rule, so you
can install it on your own phone right away.

## 5. Premium subscription

**Monetize → Products → Subscriptions → Create subscription.** The app looks for these exact IDs:

| Field | Value |
|---|---|
| Product ID | `premium_monthly` |
| Name | ScrollStop Premium |
| Base plan ID | `monthly` |
| Type | Auto-renewing, billing period 1 month |
| Price | $2.99 USD (let Play set prices for other countries) |

**Optional free trial:** in the subscription, **Add offer** on the `monthly` base plan → offer
ID e.g. `free-trial` → eligibility *New customer acquisition* → phase *Free trial*, 7 days →
Activate. The app finds it automatically and shows "Try free for 7 days, then $2.99 a month",
and Google only shows it to people who haven't had it before.

**Activate** the base plan. Play only lets you create subscriptions after a build that uses Play
Billing has been uploaded (step 4).

**Testing purchases for free:** Settings → **License testing** → add your Gmail address. Test
subscriptions renew every few minutes and cancel themselves after a few renewals. Your
lifetime licence key also unlocks Premium in the Play build.

## 6. App content (Policy → App content)

**Privacy policy:** `https://senior-ai.github.io/ScrollStop/privacy.html` (or, before the site is
live, `https://github.com/Senior-ai/ScrollStop/blob/main/PRIVACY.md`)

**Ads:** No, the app doesn't contain ads.

**App access:** "All or some functionality is restricted". Add one instruction set:
> Premium (hiding the Reels and Shorts buttons, daily limit, strict hours, weekly chart) needs a
> subscription. To review it without paying: open ScrollStop → Premium → tap "Have a licence
> key?" → paste the key below → Save. Accessibility must be switched on for ScrollStop (the app
> walks you through it).
>
> Licence key: *(paste the contents of `play-review-license.txt`)*

**Content rating:** fill in the questionnaire as a *Utility, productivity, communication or
other* app and answer **No** to every content question (no violence, user-generated content,
sharing, location, purchases of physical goods, etc.). Expected result: Everyone / PEGI 3.

**Target audience:** 13 and over (choose 13–15, 16–17 and 18+). Not designed for children.

**News app:** No. **Government app:** No. **Financial features:** None. **Health:** None.

**Data safety:**

| Question | Answer |
|---|---|
| Does your app collect or share any of the required user data types? | **No** |
| Is all of the user data collected by your app encrypted in transit? | (not asked when nothing is collected) |
| Do you provide a way for users to request that their data is deleted? | (not asked when nothing is collected) |

Purchases are handled by Google Play, so they don't count as data ScrollStop collects.

**Accessibility API declaration** (appears after the first upload, under App content →
Sensitive permissions / Accessibility API):

- *Is your app an accessibility tool?* **No** (the manifest declares `isAccessibilityTool="false"`).
- *Core functionality that needs the Accessibility API:*
  > ScrollStop is a digital wellbeing app that adds a pause before short-video feeds. It uses
  > the AccessibilityService API to detect which app is in the foreground and whether the
  > Instagram Reels or YouTube Shorts player is on screen (by view ID), so it can show a
  > breathing or quiz pause over that feed only. When the user chooses to leave, it performs
  > the Back or Home global action, or taps the app's own Home tab. With the optional Premium
  > setting, it locates the Reels/Shorts tab button (by view ID, or by its label in YouTube's
  > bottom bar) to cover it with an overlay. It does not read text the user types or content
  > of messages or videos, and no data leaves the device (the app has no INTERNET
  > permission).
- *Prominent disclosure:* shown in-app before the user is sent to Accessibility settings
  ("How ScrollStop uses Accessibility", with Agree / No thanks).
- *Video:* Google asks for a short video (an unlisted YouTube link is fine). Record your phone
  screen showing: opening ScrollStop → tapping "Open Accessibility" → the disclosure → Agree →
  switching on ScrollStop pause → opening Instagram Reels → the pause appearing → "Take me out
  of Reels".

## 7. Store listing (Grow → Store presence → Main store listing)

Copy from `fastlane/metadata/android/en-US/`:

| Field | File |
|---|---|
| App name | `title.txt` |
| Short description | `short_description.txt` |
| Full description | `full_description.txt` |
| App icon (512 × 512) | `images/icon.png` |
| Feature graphic (1024 × 500) | `images/featureGraphic.png` |
| Phone screenshots (1080 × 2160) | `images/phoneScreenshots/*.png` |

**Category:** Productivity. **Contact email:** required, and shown publicly.

## 8. Testing, then production

1. **Internal testing:** add yourself, install from the opt-in link, and check the pause,
   quiz, import and a test subscription on your phone.
2. **Closed testing:** create a track, add at least 12 testers (Gmail addresses or a Google
   Group) and keep them opted in for 14 days. Testers just need to install it.
3. **Apply for production** from the Dashboard once the 14 days are up, then roll out.

Expect Google's first review of an app using the Accessibility API to take longer than usual,
and possibly to come back with questions about the declaration.

## Releasing updates

Raise `versionName` and `versionCode` in `app/build.gradle.kts` and push to `main`. GitHub
Actions publishes the GitHub release and uploads a signed Play bundle as an artifact. Upload that
bundle to Play Console. (Automatic uploads to Play can be added later with a Play service account.)

## Notes

- **Licence keys in the Play build:** "Have a licence key?" lets you (and Google's reviewers)
  unlock Premium without paying. Google Play's payments policy requires paid features in Play
  apps to be sold through Play Billing, so keep licence keys for free uses like these; don't
  sell them while the app is on Play.
- **Accessibility review:** Google reviews apps that use the Accessibility API for non-accessibility
  purposes closely. The disclosure, declaration and video above are what it checks.
