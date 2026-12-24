<div align="center">

<img src="docs/icon.png" width="120" alt="Falak app icon, a four-star constellation over a village sky with palm trees" />

# Falak

**Learn automation by fixing broken workflows.**

An offline Android app where every workflow is a constellation. You watch it fail, tap the star you'd fix, and it runs again.

[![Build APK](https://github.com/Mohamed-Abdulhalim/falak-app/actions/workflows/android.yml/badge.svg)](https://github.com/Mohamed-Abdulhalim/falak-app/actions/workflows/android.yml)

[**Download the APK**](https://github.com/Mohamed-Abdulhalim/falak-app/releases/latest/download/falak.apk)

<img src="docs/screens.png" width="900" alt="Five Falak screens: a broken workflow under a city sky, the same idea fixed under a village sky, the explanation sheet, an expert fault under a desert sky and the map" />

</div>

---

## Why I built this

Tutorials show automations that work. Real ones break: an order arrives twice, a list stops at 100 rows, a backup quietly stops running and nobody hears about it.

You learn the most from those moments, so I put 24 of them in an app. فلك means the sky, and the path a star follows through it.

## How a fault works

1. **Run it.** Light travels between the stars, and something goes wrong in front of you
2. **Tap the star you'd fix.** Wrong picks explain themselves, and some are nearly right
3. **Watch the fix.** A new star appears and the same data runs through it properly
4. **Read why.** The idea, how to do it in practice, what catches people who already know it, and when to skip it

The animations aren't videos. A small simulator moves every signal through the workflow, with its delays, failures and retries.

## The sky is your level

Darker skies show more stars, so the better you get, the more you see.

| Sky | What breaks there |
|---|---|
| **City** | Triggers, field names, pages of data, if and else, time zones, reading errors |
| **Town** | Webhooks, one bad row, matching lists, rate limits, retries, secrets |
| **Village** | Duplicates, queues, half-finished runs, wrong AI answers, human approval, checking totals |
| **Desert** | Silent failure, race conditions, replays, cost per run, changing live systems, when not to automate |

A few questions at the start work out which sky is yours.

## How it works

- **A night that ends.** 3 new faults (or 1, 2 or 5), then it's done until tomorrow.
- **It checks you kept it.** Fixed faults come back after 3 days, then 7, 21 and 60, flipped left to right so you can't just remember where to tap.
- **The map shows everything.** Tap any star to play its fault, whenever you like.
- **It's offline.** No account, no tracking, no notifications.
- **It updates when I say so.** One button checks this repo for new faults. A broken pack is refused and the old one stays.

The ideas apply to any tool. The practical steps use n8n, and I checked them against its docs in December 2026.

## Install it

1. On your Android phone, open [falak.apk](https://github.com/Mohamed-Abdulhalim/falak-app/releases/latest/download/falak.apk)
2. If Android asks, allow your browser to install unknown apps
3. Tap **Install**

New versions install over the old one and keep your progress. It needs Android 8 or newer.

## Adding faults

Everything is in [`content/faults.json`](content/faults.json): the stars, the links, the signals and the words. Add a fault, raise `version` by one, and merge. The app picks it up from **Map, Update faults**, with no reinstall. The tests refuse signals that travel where there's no link and labels that overlap.

## Built with

| | |
|---|---|
| **App** | Kotlin and Jetpack Compose |
| **Skies** | Painted in code at startup, with no image files |
| **Type** | Handjet and Onest, both under the [Open Font License](licenses) |
| **Tests** | JUnit and Robolectric, including fixing all 24 faults on two screen sizes |
| **Builds** | GitHub Actions tests every pull request and publishes the APK from `main` |

Its sisters are [Khazna](https://github.com/Mohamed-Abdulhalim/khazna-app), about money, and [Maadan](https://github.com/Mohamed-Abdulhalim/maadan-app), about people.

## Run it yourself

```bash
git clone https://github.com/Mohamed-Abdulhalim/falak-app.git
cd falak-app
./gradlew assembleDebug
```

You need Java 17 or newer and the Android SDK. The key in `signing/` is public on purpose, so every build can install over the last one. Use your own if you publish a fork.

---

<div align="center">

Made in Cairo by **Mohamed Abdelhalim** · [halim.pro](https://halim.pro)

<sub>MIT licensed.</sub>

</div>
