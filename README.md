# Rider Health

A health and nutrition app for delivery riders in the UAE, with a wearable band (Polar Loop).
It works out what each person needs to eat and drink, helps them log food and drinks quickly,
and gives a daily health score. Later stages add the band, health alerts and Rider mode
(crash detection).

Design specs are in [`docs/`](docs): `nutrition-spec.md`, `band-and-health-spec.md`, `crash-detection-spec.md`.

## Status: stages 1 to 4 done

| Stage | What | Status |
|---|---|---|
| 1a | Project set-up, profile, daily calorie, protein and water targets | Done |
| 1b | Food search, portions, quick add, favourites, own foods, drinks, meal feedback, meal-gap reminder, daily score, calendar | Done |
| 2 | Pretend band, effort ring, heat / exhaustion alerts, breaks, tiredness hint, trends, streaks and badges | Done (real Polar Loop connection added when the bands arrive) |
| 3 | Rider mode: shift, crash detection, countdown, emergency text, SOS, shade and water map, safety log | Done (test on a real phone; alerts go only to a test number) |
| 4 | Voice food logging, food photos, Hindi / Urdu / Arabic, testing and fixes | Done (translations to be checked by native speakers) |

## Open it in Android Studio

1. Open Android Studio and choose **File > Open**, then pick this folder (`rider-safety-app`).
   If you haven't downloaded it yet: **File > New > Project from Version Control**, paste
   `https://github.com/Daksh-the-nerd/rider-safety-app`, and click **Clone**.
2. Wait for **Gradle sync** to finish (bottom of the window). The first time takes a few minutes.
3. Create a phone simulator if you don't have one: **Tools > Device Manager > + (Create device)**,
   pick **Pixel 8**, then the latest system image (download it if asked), then **Finish**.
4. Choose the **app** run configuration and the simulator at the top, then press the green **Run** button.

## What to try

1. Go through setup, one question per screen: language, name, then the rest. Tap a number to type it. Contacts and health can be skipped.
2. **Today:** the three goal rings (Food, Water, Breaks), the **Add water / Add chai / Add meal** buttons, your usual foods (one tap logs them), the effort line and your streak.
3. **Food:** search "biryani", pick how much, press Add, and see the pop-up. **New food** adds your own.
4. **Drinks:** tap a coloured button; the glasses fill up. Reaching the water goal shows "Water done for today!".
5. **Band:** tap **Use pretend band** (it adds two weeks of made-up history), then try **Hot afternoon** (heat alert in about a minute) and **Exhausted** (break alert in about a minute).
6. **Progress:** Calendar, Trends and Badges.
7. **Profile:** tap any line to change it.
8. With the pretend band, every waiting time is 10 times shorter. Switching it off deletes its made-up data.
9. **Rider mode:** tap **Start shift** on Today and allow location. Try **Shade & water**, hold **SOS** for 3 seconds, and **Pretend crash** (test builds only) for the "are you OK?" countdown. **End shift** shows the summary. **Profile → Safety log** lists every shift and crash check; set the test number there first, because alerts go only to it for now.
11. **Food by voice or photo:** on Food, tap **Say it** and say what you ate in any of the four languages ("2 roti, dal and chai"), check the list and tap **Add all**. **Take photo** suggests dishes from the picture; pick one and how much. If the phone cannot listen, you can type instead.
12. **Languages:** Profile → Language. Urdu and Arabic show right to left.
10. Crash rule: with the band on, a crash needs a very sudden speed drop (30 km/h within 1.5 s) **and** a heart-rate spike (30 bpm) together; other signs only make it more certain. On the emulator, **Extended controls → Location** can play a GPS route.

## How the code is organised

Each feature is its own module, so one can change without rewriting the rest.

| Module | What it holds |
|---|---|
| `app` | Starts the app and switches between the tabs |
| `core` | Shared design: colours, text sizes, big buttons, cards |
| `health-engine` | All calculations, in plain Kotlin with no Android code: targets, feedback, meal-gap rule, daily score |
| `data` | Storage on the phone (Room database), the food list, repositories |
| `profile` | First-time setup and the profile screen |
| `nutrition` | Food and drink logging, feedback messages, meal-gap reminder |
| `today` | Today screen, goals, streak, badges, weekly summary, daily score and calendar |
| `health` | Band tab, pretend band, health monitor, effort, alerts, break timer, trends |

Every number a dietitian or doctor should decide is in two files:
`health-engine/src/main/kotlin/app/riderhealth/engine/NutritionSettings.kt` (food and drink) and
`health-engine/src/main/kotlin/app/riderhealth/engine/HealthSettings.kt` (warning thresholds).
All of them are listed, with who must confirm each, in the "Rider Health: things to confirm" doc.
The food list is built by `scripts/make_foods.py` into `data/src/main/assets/foods.json`.

## Photo recognition

Food photos are recognised by Claude through a small server in `photo-server/` (Cloudflare). Setup steps are in `photo-server/README.md`. Until the server address is set in `gradle.properties` (`riderPhotoServerUrl`), photos use the phone's own suggestions.

## Important limits

- **Placeholder targets.** Protein, carbohydrate, fat and water targets use placeholder values until a dietitian sets them.
- **Approximate food values.** The 108 foods use approximate typical values, each marked `approximate`. A dietitian should check them against published tables before real users rely on them.
- **Warning thresholds are starting values** (heat index 32 °C, heart rate 180 − age, skin +1 °C; over-exhaustion at 85% of maximum heart rate for 10 minutes) until a doctor confirms them.
- **No real band yet.** Connect band says "Band not found" until the Polar Loop code is added; the emulator has no Bluetooth, so that needs a real Android phone.
- **Alerts only while the app is open.** A background service for whole shifts comes with the real band.
- **Weather** uses Open-Meteo for Dubai for the real band; the pretend band pretends the weather.
- **English only** for now. Hindi, Urdu and Arabic come in stage 4 (all text is already in `strings.xml` files, ready for translation).
- All data stays on the phone. Nothing is sent anywhere.

## Run the tests

In Android Studio's terminal: `./gradlew test`

There are 50 test results:
- 38 check every calculation: targets, feedback, meal-gap rule, daily score, heat index, maximum heart rate, effort levels, heat and over-exhaustion alerts, breaks, tiredness, streaks, badges and goals.
- 10 check the food list (5 tests, run for both build types).
- 2 open the whole app on the computer (no phone) and tap through setup, logging food and water, the pop-ups, Profile editing, the pretend band, every alert, the break timer, Progress, trends, badges and the weekly summary, saving a picture of each screen to `app/build/screens`.

Two bugs that test found were fixed before hand-over: the top of the calorie range was cut off instead of rounded, and meal feedback didn't appear until the Today screen had loaded.
