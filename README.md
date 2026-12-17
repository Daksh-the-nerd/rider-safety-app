# Rider Health

A health and nutrition app for delivery riders in the UAE, with a wearable band (Polar Loop).
It works out what each person needs to eat and drink, helps them log food and drinks quickly,
and gives a daily health score. Later stages add the band, health alerts and Rider mode
(crash detection).

Design specs are in [`docs/`](docs): `nutrition-spec.md`, `band-and-health-spec.md`, `crash-detection-spec.md`.

## Status: stage 1 (1a + 1b) done

| Stage | What | Status |
|---|---|---|
| 1a | Project set-up, profile, daily calorie, protein and water targets | Done |
| 1b | Food search, portions, quick add, favourites, own foods, drinks, meal feedback, meal-gap reminder, daily score, calendar | Done |
| 2 | Polar Loop band, pretend band, heat / exhaustion / tiredness alerts, trends, pain check-in | Next |
| 3 | Rider mode: crash detection, countdown, emergency text, SOS, map and weather | Later |
| 4 | Voice food logging, food photos, Hindi / Urdu / Arabic, testing and fixes | Later |

## Open it in Android Studio

1. Open Android Studio and choose **File > Open**, then pick this folder (`rider-safety-app`).
   If you haven't downloaded it yet: **File > New > Project from Version Control**, paste
   `https://github.com/Daksh-the-nerd/rider-safety-app`, and click **Clone**.
2. Wait for **Gradle sync** to finish (bottom of the window). The first time takes a few minutes.
3. Create a phone simulator if you don't have one: **Tools > Device Manager > + (Create device)**,
   pick **Pixel 8**, then the latest system image (download it if asked), then **Finish**.
4. Choose the **app** run configuration and the simulator at the top, then press the green **Run** button.

## What to try

1. Go through setup: language, age, sex, height, weight, work, food preferences. Contacts and health details can be skipped.
2. See your daily targets, then **Start using the app**.
3. **Food** tab: search "biryani" or "roti", pick a portion, and read the feedback.
4. Star a food to make it a favourite. Try **Add your own food**.
5. **Drinks** tab: tap water, tea or cola. Watch the water bar and sugar.
6. **Today** tab: calories, protein and water against targets, the meals list (change amount or delete), and the score so far.
7. **Calendar** tab: today's coloured square. Tap it for the score breakdown.
8. **Profile** tab: change your weight and press Save; the targets update.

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
| `today` | Today screen, daily score and calendar |

Every number a dietitian should decide is in one file:
`health-engine/src/main/kotlin/app/riderhealth/engine/NutritionSettings.kt`.
The food list is built by `scripts/make_foods.py` into `data/src/main/assets/foods.json`.

## Important limits

- **Placeholder targets.** Protein, carbohydrate, fat and water targets use placeholder values until a dietitian sets them.
- **Approximate food values.** The 108 foods use approximate typical values, each marked `approximate`. A dietitian should check them against published tables before real users rely on them.
- **Effort and breaks** in the daily score show "Not measured yet" until the band (stage 2) and Rider mode (stage 3).
- **English only** for now. Hindi, Urdu and Arabic come in stage 4 (all text is already in `strings.xml` files, ready for translation).
- All data stays on the phone. Nothing is sent anywhere.

## Run the tests

In Android Studio's terminal: `./gradlew test`

There are 31 tests:
- 25 check every calculation (targets, feedback, meal-gap rule, daily score) against worked examples.
- 5 check the food list (every food complete, diet and allergen rules, search).
- 1 opens the whole app on the computer (no phone) and taps through setup, logging biryani and water, Today, Calendar and Profile.

Two bugs that test found were fixed before hand-over: the top of the calorie range was cut off instead of rounded, and meal feedback didn't appear until the Today screen had loaded.
