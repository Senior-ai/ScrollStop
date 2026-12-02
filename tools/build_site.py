#!/usr/bin/env python3
"""Writes the ScrollStop website (site/*.html) from the page bodies below.

Run after editing: python3 tools/build_site.py. GitHub Actions publishes site/ to GitHub Pages.
"""
import pathlib

SITE = pathlib.Path(__file__).resolve().parent.parent / "site"
APK = "https://github.com/Senior-ai/ScrollStop/releases/latest/download/ScrollStop.apk"
REPO = "https://github.com/Senior-ai/ScrollStop"
ISSUES = REPO + "/issues"
PLAY_SUBSCRIPTIONS = "https://play.google.com/store/account/subscriptions"
UPDATED = "1 December 2026"

NAV = [("index.html", "Home"), ("support.html", "Support"), ("privacy.html", "Privacy"), ("terms.html", "Terms")]


def page(filename: str, title: str, description: str, body: str, hero: str = "") -> None:
    nav = "".join(
        f'<a href="{href}"{" aria-current=\"page\"" if href == filename else ""}>{label}</a>' for href, label in NAV
    )
    html = f"""<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{title}</title>
<meta name="description" content="{description}">
<meta name="theme-color" content="#F5F3FA" media="(prefers-color-scheme: light)">
<meta name="theme-color" content="#15132A" media="(prefers-color-scheme: dark)">
<link rel="icon" href="img/favicon.png">
<link rel="stylesheet" href="style.css">
</head>
<body>
<header class="top"><div class="wrap">
<img src="img/icon.png" alt="">
<a class="home" href="index.html">ScrollStop</a>
<nav aria-label="Site">{nav}</nav>
</div></header>
{hero}
<main class="wrap">
{body}
</main>
<footer><div class="wrap">
<span class="quiet">ScrollStop. No ads, no tracking, no account.</span>
<a href="support.html">Support</a>
<a href="privacy.html">Privacy policy</a>
<a href="terms.html">Terms of use</a>
<a href="{REPO}">Source code</a>
</div></footer>
</body>
</html>
"""
    (SITE / filename).write_text(html, encoding="utf-8")


TIDE = """<div class="tide" aria-hidden="true">
<svg viewBox="0 0 2400 180" preserveAspectRatio="none">
<defs><linearGradient id="sea" x1="0" y1="0" x2="0" y2="1">
<stop offset="0" stop-color="var(--tide-crest)"/><stop offset="1" stop-color="var(--tide-deep)"/></linearGradient></defs>
<path class="swell" d="M0 40 C 200 0, 400 80, 600 40 S 1000 0, 1200 40 S 1600 80, 1800 40 S 2200 0, 2400 40 V180 H0 Z"/>
<path class="wave" fill="url(#sea)" d="M0 70 C 200 40, 400 100, 600 70 S 1000 40, 1200 70 S 1600 100, 1800 70 S 2200 40, 2400 70 V180 H0 Z"/>
</svg></div>"""

page(
    "index.html",
    "ScrollStop: a breath before the scroll",
    "ScrollStop puts a calm pause between you and Instagram Reels and YouTube Shorts. Private by design: no internet access, no account, no tracking.",
    hero=f"""<section class="hero"><div class="wrap">
<h1>A breath before the scroll.</h1>
<p class="lead">ScrollStop puts a calm pause between you and Instagram Reels and YouTube Shorts. Breathe, or answer a question. Then decide.</p>
<div class="actions">
<a class="button" href="{APK}">Download for Android</a>
<span class="soon">Coming soon to Google Play</span>
</div>
</div>{TIDE}</section>""",
    body=f"""
<h2>How it works</h2>
<p>Open Reels or Shorts and ScrollStop steps in first: a slow breath with a rising and falling tide, or a quick quiz question. Then one honest question: <em>still want to scroll?</em> Take yourself out of the feed, or choose to watch for 1, 5 or 15 minutes. When your time is up, ScrollStop tells you.</p>
<div class="shots" role="list">
<img role="listitem" src="img/breathing.webp" width="540" height="1080" alt="The breathing pause: a countdown over a rising tide">
<img role="listitem" src="img/choice.webp" width="540" height="1080" alt="The choice: Still want to scroll? with Take me out of Reels">
<img role="listitem" src="img/quiz.webp" width="540" height="1080" alt="Quiz mode: a multiple-choice question">
</div>

<h2>Only the feed is paused</h2>
<p>Messages, search, your subscriptions and the rest of each app keep working as normal. ScrollStop can also pause whole apps before they open, for apps that are all feed.</p>
<ul class="plain">
<li>Breathe or quiz: mental maths, world capitals, vocabulary, science, or your own study decks from Quizlet, Anki or a chatbot</li>
<li>Optionally harder each time you reopen the same feed</li>
<li>Honest counters: how often you paused today, and how often you said no</li>
</ul>

<h2>Private by design</h2>
<p>ScrollStop has no internet access. No account, no ads, no analytics. Nothing you do leaves your phone. It uses Android's Accessibility service only to notice which app is open and whether Reels or Shorts is on screen, and it explains exactly how before you switch it on. <a href="privacy.html">Read the privacy policy</a>.</p>

<h2>Premium</h2>
<p>$2.99 a month on Google Play, for when a pause isn't enough:</p>
<ul class="plain">
<li>Hide the Reels and Shorts buttons</li>
<li>Daily limits on how often you can choose to watch</li>
<li>Strict hours with no watching at all, like work hours or late at night</li>
<li>Your week at a glance</li>
</ul>
<p class="quiet">Cancel any time in Google Play. <a href="support.html#cancel">How to cancel</a>.</p>
""",
)

page(
    "privacy.html",
    "Privacy policy · ScrollStop",
    "ScrollStop's privacy policy: no data is collected, nothing leaves your phone.",
    body=f"""
<h1 style="margin-top:48px">Privacy policy</h1>
<p class="quiet">Last updated: {UPDATED}</p>
<p class="lead">In short: nothing leaves your phone.</p>

<h2>What ScrollStop collects</h2>
<p>Nothing. ScrollStop has no internet access, no account, no analytics, no advertising and no crash reporting service. It does not collect, transmit, sell or share any personal or sensitive data.</p>

<h2>What ScrollStop accesses on your phone, and why</h2>
<p>ScrollStop uses Android's <strong>Accessibility service</strong>, which you switch on yourself after reading an in-app explanation. It uses it only to:</p>
<ul class="plain">
<li><strong>Know which app is open</strong>, so it can pause the apps you chose to guard.</li>
<li><strong>Notice when Instagram Reels or YouTube Shorts is on screen</strong>, by checking whether the Reels or Shorts player is present, so it can pause just those feeds.</li>
<li><strong>If you turn on "Hide the Reels and Shorts buttons"</strong>: find where those buttons are (in YouTube, by reading the labels of the buttons in the bottom bar), to cover them.</li>
<li><strong>When you choose "No"</strong>: press Back, tap the app's Home tab, or go to the home screen, to take you out of the feed.</li>
</ul>
<p>It does not read what you type, your messages, posts, comments or videos.</p>

<h2>What ScrollStop stores</h2>
<p>Only on your phone, in the app's private storage: your settings, today's pause counters, a 60-day history of daily totals (pauses, times you said no, minutes you chose to watch), quiz decks you import, and a Premium licence key if you enter one. This data is excluded from cloud backups and device transfers. Uninstalling ScrollStop deletes it.</p>
<p>Quiz decks are imported only when you paste text, pick a file with Android's file picker, or share content to ScrollStop, and only after you tap Import.</p>

<h2>Diagnostics</h2>
<p>The Diagnostics screen keeps a short log, in memory only, of which app was in front, whether Reels or Shorts was detected, and what ScrollStop did. It contains no screen content. It leaves your phone only if you tap Share report and choose where to send it.</p>

<h2>Purchases</h2>
<p>If you subscribe to ScrollStop Premium in the Google Play version, the payment is handled entirely by Google Play under <a href="https://policies.google.com/privacy">Google's privacy policy</a>. ScrollStop only learns whether your subscription is active. The Google Play version also includes Google's billing library; ScrollStop removes its log uploader, and without internet access it can't send anything.</p>

<h2>Deleting your data</h2>
<p>There is no account and no data on any server. To delete everything ScrollStop stored, uninstall it, or go to Settings → Apps → ScrollStop → Storage → Clear data.</p>

<h2>Children</h2>
<p>ScrollStop is not directed at children under 13.</p>

<h2>Changes</h2>
<p>Changes to this policy are published on this page, with the date above updated.</p>

<h2>Contact</h2>
<p>Questions about privacy: <a href="{ISSUES}">open an issue on GitHub</a>.</p>
""",
)

page(
    "support.html",
    "Support · ScrollStop",
    "Help with installing and setting up ScrollStop, cancelling Premium, refunds and deleting your data.",
    body=f"""
<h1 style="margin-top:48px">Support</h1>

<h2>Setting up</h2>
<p>Open ScrollStop and follow its two steps. If you installed it from Google Play, only the second applies.</p>
<ol>
<li><strong>Allow restricted settings</strong> (downloaded APK only): Settings → Apps → ScrollStop → ⋮ → Allow restricted settings. This applies to ScrollStop only.</li>
<li><strong>Turn on ScrollStop pause</strong>: in ScrollStop, tap Open Accessibility, read how it's used, tap Agree, then switch on ScrollStop pause (on Samsung: Installed apps → ScrollStop pause).</li>
</ol>

<h3>"App blocked" or "App not installed" when installing the APK</h3>
<p>Android blocks apps that use Accessibility when they don't come from an app store. Turn off Play Protect (Play Store → your profile → Play Protect → ⚙) and, on Samsung, Auto Blocker (Settings → Security and privacy) while installing, then turn them back on. If it says "App not installed" over an older version, uninstall ScrollStop first and install again.</p>

<h3>The pause doesn't appear</h3>
<p>Check that ScrollStop pause is still on in Accessibility settings, and set ScrollStop's battery use to Unrestricted (Settings → Apps → ScrollStop → Battery). Then open Diagnostics at the bottom of ScrollStop's main screen, switch on the live status, and open Reels: it shows exactly what ScrollStop sees. Share the report with us if something looks wrong.</p>

<h2 id="cancel">Cancelling Premium</h2>
<p>Premium is a Google Play subscription, so you cancel it in Google Play:</p>
<ol>
<li>Open <a href="{PLAY_SUBSCRIPTIONS}">Google Play subscriptions</a> (or Play Store → your profile → Payments &amp; subscriptions → Subscriptions).</li>
<li>Choose <strong>ScrollStop Premium</strong> and tap <strong>Cancel subscription</strong>.</li>
</ol>
<p>You keep Premium until the end of the period you've paid for. Uninstalling ScrollStop does <strong>not</strong> cancel the subscription. In ScrollStop, Premium → Manage subscription takes you to the same page.</p>

<h2>Refunds</h2>
<p>Payments go through Google Play, which handles refunds. See <a href="https://support.google.com/googleplay/answer/2479637">Google Play's refund help</a>, or <a href="{ISSUES}">contact us</a> and we'll help.</p>

<h2>Deleting your data</h2>
<p>ScrollStop has no account and keeps no data on any server, so there is nothing to request. Everything it stores stays on your phone: uninstall it, or use Settings → Apps → ScrollStop → Storage → Clear data, to delete it all.</p>

<h2>Licence keys</h2>
<p>If you were given a licence key, enter it in ScrollStop under Premium → Have a licence key? Keys are personal; please don't share them.</p>

<h2 id="contact">Contact</h2>
<p><a href="{ISSUES}">Open an issue on GitHub</a>. For a problem with the pause, attach the Diagnostics report: it contains your phone model, app versions and ScrollStop's own events, never what's on your screen.</p>
""",
)

page(
    "terms.html",
    "Terms of use · ScrollStop",
    "Terms of use for ScrollStop and ScrollStop Premium.",
    body=f"""
<h1 style="margin-top:48px">Terms of use</h1>
<p class="quiet">Last updated: {UPDATED}</p>

<h2>Using ScrollStop</h2>
<p>ScrollStop is a digital wellbeing tool that adds a pause before short-video feeds and other apps you choose. By installing or using it you agree to these terms.</p>
<p>ScrollStop works alongside other apps, including Instagram and YouTube, which can change at any time. We can't guarantee it will detect every feed on every phone or version of those apps. ScrollStop is not affiliated with Instagram, LLC or Google LLC.</p>

<h2>Premium subscription</h2>
<ul class="plain">
<li>ScrollStop Premium costs $2.99 a month in the United States; Google Play shows the price in your country, including any taxes.</li>
<li>It's billed to your Google Play account and renews every month until you cancel.</li>
<li>If a free trial is offered, you're charged when it ends unless you cancel before then. Each person can have one trial.</li>
<li>You can cancel any time in Google Play (<a href="support.html#cancel">how</a>). You keep Premium until the end of the period you've paid for.</li>
<li>Refunds are handled by Google Play under its refund policies.</li>
<li>If we change the price, Google Play tells you in advance, and you can cancel before it applies.</li>
</ul>

<h2>Licence keys</h2>
<p>A licence key unlocks Premium for the named person on their own devices. It may not be sold, shared publicly or transferred.</p>

<h2>Open source</h2>
<p>ScrollStop's source code is published at <a href="{REPO}">github.com/Senior-ai/ScrollStop</a>. Fonts and libraries it includes are used under their own licences.</p>

<h2>No warranty</h2>
<p>ScrollStop is provided "as is", without warranties of any kind. It is a self-help tool, not medical or psychological treatment. To the extent the law allows, we aren't liable for indirect or consequential losses from using it. Nothing in these terms limits rights you have under consumer law.</p>

<h2>Changes</h2>
<p>We may update these terms. Changes are published on this page with the date above updated; continuing to use ScrollStop after that means you accept them.</p>

<h2>Contact</h2>
<p><a href="{ISSUES}">Open an issue on GitHub</a>.</p>
""",
)

page(
    "404.html",
    "Page not found · ScrollStop",
    "This page doesn't exist.",
    body="""
<h1 style="margin-top:48px">Nothing to scroll here.</h1>
<p class="lead">This page doesn't exist. Take a breath, then head <a href="index.html">home</a>.</p>
""",
)

print("Wrote", ", ".join(sorted(p.name for p in SITE.glob("*.html"))))
