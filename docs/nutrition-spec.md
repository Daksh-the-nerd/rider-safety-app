# Nutrition and daily health: design spec (version 1)

Status: **draft for review**, 17 December 2026

This document says, in plain words, how the app's nutrition features and daily health score should work. The code follows it. If something here is wrong, change it here first. The band, health alerts and crash detection have their own specs: `band-and-health-spec.md` and `crash-detection-spec.md`.

**The app is a health and nutrition app first.** It starts with delivery riders in the UAE, and is built so that other people (outdoor workers, athletes, anyone) can use the same nutrition and health core later, without rider mode.

**All advice is general wellness guidance, not medical or dietary treatment.** A dietitian or nutrition expert checks the targets and the wording before people use it.

---

## 1. What this covers

**In (stage 1):**
1. Daily targets: calories, protein, carbohydrate, fat and water.
2. Logging food: search, quick add, favourites and portion size.
3. Logging drinks: water, tea, coffee, cola, juice and energy drinks.
4. Feedback on meals and on the day.
5. Meal-gap reminders.
6. Food preferences and allergies.
7. Weight check-ins.
8. The end-of-day health score and the calendar.

**Later (stage 4):** voice food logging in any language, and food photo recognition. The design leaves room for both (section 4).

---

## 2. Daily targets

Targets are shown as a **range** ("about 2,600 to 2,900 kcal"), never a single exact number, because every estimate has some error.

### Calories
- **Resting calories** from age, sex, weight and height, using the **Mifflin–St Jeor** formula.
- **Plus calories burned** that day:
  - with the band: from heart rate and movement (see `band-and-health-spec.md`)
  - without the band: from the phone's activity estimate and riding time
- The target **updates through the day** as more calories are burned. A long, hot shift raises it.

### Protein, carbohydrate and fat
- Protein: a target per kilogram of body weight, higher on heavy-effort days.
- Carbohydrate and fat: a share of the calorie target.
- The exact values **are set by the dietitian**, not guessed in code. They live in one settings file.

### Water
- **Everyday need** from body weight.
- **Plus sweat loss**, estimated from effort, heat and humidity.
- Riders told the survey that water is not a problem for them, so water stays **light**: one target, one-tap logging, and reminders **only on hot, high-effort days**.
- When sweat loss is very high, the app suggests oral rehydration salts or electrolyte tablets, because plain water does not replace salts.

---

## 3. Logging food and drinks

**Goal: any meal logged in under 10 seconds, in a few taps.** Logging only happens when stopped, never while riding.

### Food
- **Search** a built-in list of foods and dishes.
- **Quick add**: recent meals and a "same as yesterday's lunch" button.
- **Favourites**: one tap for meals eaten often.
- **Portion size** in everyday measures (1 roti, 1 plate, 1 bowl, 1 cup, 1 sandwich), shown with a small picture, not grams.
- The user can **edit or delete** any entry.

### The food list
- A starter list of foods and dishes **common in the UAE**: South Asian (rice, roti, dal, biryani, curries), Arab (shawarma, hummus, falafel, manakish), fast food, snacks, fruit and drinks.
- Each item has calories, protein, carbohydrate, fat, sugar and salt **per everyday portion**.
- Values must come from **published food composition tables**, with each item's source recorded. The stage 1 starter list (108 foods) uses **approximate typical values, each marked approximate**, until a dietitian checks them against published tables.
- The list ships inside the app, so it **works offline**.
- Users can add their own foods.

### Drinks
- One-tap buttons for water, tea (with or without sugar), coffee, cola, juice and energy drinks.
- **Sugar and caffeine are counted**, and the app notes gently when either is high for the day, using published guidance chosen by the dietitian.

---

## 4. Room for voice and photos (stage 4)

- **Voice food logging:** the user taps the microphone and says what they ate in the language they are comfortable with, for example "do roti aur dal", "shawarma and a Pepsi" or a mix of languages. The app turns speech into text with the phone's speech service, picks out the foods and amounts, matches them to the food list, and shows them for a **one-tap confirm or correction**. Nothing is logged until the user confirms.
  - The phone's speech service (usually Google's) supports English, Hindi, Urdu and Arabic, but on many phones it **needs an internet connection** and the voice is processed by that service. The app says this the first time, and typing stays available offline.
  - Food names in each language are added to the food list's other names (for example "chawal" for rice), so matching works across languages.
- **Food photo recognition:** the user snaps a meal, the app suggests what it might be and the portion, and **the user always confirms or corrects it**. It must be tested on real meals (thalis, curries, mixed plates) before it is relied on.
- Both feed the same food log, so nothing else changes when they arrive.
- **Barcode scanning was dropped** on 17 December 2026.

---

## 5. Feedback

### After each meal
- A short message comparing the meal with what is left for the day, for example:
  - "Good meal. You still need about 900 kcal today."
  - "Low on protein today. Dal, eggs, chicken or yoghurt would help."
- Suggestions **respect food preferences** and favour **simple, affordable** foods.

### At the end of the day
- How the day compared with the targets, in one or two sentences.

### Wording rules
- Friendly and practical. **No shaming, no "bad foods", no punishment** for missed targets.
- The default goal is **eating enough for the work done**, not weight loss. Riders working 12-hour shifts are more likely to eat too little than too much.
- The app **never suggests eating very little** or skipping meals, whatever the target.
- Weight loss or gain goals are added only after the dietitian agrees how to do it safely.

---

## 6. Meal-gap reminders

- If nothing has been logged for a long stretch during a shift (for example 6 hours), the phone says once: "It's been a while since you ate. A quick snack will help you keep going."
- Only when the rider is stopped or moving slowly. Never more than once every 2 hours.
- The gap length is a setting the dietitian can change.

---

## 7. Food preferences and allergies

Set in the profile and editable any time:
- Diet: halal, vegetarian, vegan, Jain, no beef, no pork, other.
- Allergies and foods to avoid.
- Favourite foods.

Suggestions and the food list's default ordering follow these. Allergens in a logged food are flagged.

---

## 8. Weight check-ins

- A reminder **once a month** to enter weight, because targets depend on it.
- BMI is shown **with a plain explanation**, never as a judgement.
- Weight history is shown as a simple line over months.

---

## 9. Daily health score

An end-of-day score **out of 100**, with a calendar of past days (green, yellow or red).

| Part | Points | What earns them |
|---|---|---|
| Eating enough for the day's effort | 35 | Calories and protein within the target range |
| Drinks | 15 | Water near target; sugar and caffeine not too high |
| Effort in a safe range | 25 | Little time in the red effort zone |
| Breaks taken | 25 | Breaks taken when the app suggested them |

The points split is a **starting proposal** to be agreed. Tapping a day shows its meals, drinks, effort and breaks. Days with no data show as grey, not red.

---

## 10. Privacy

- Everything stays **on the phone**. Nothing is sent to a server.
- Food, weight and health details are **never shared with an employer** unless the user chooses to share them.
- The user can export or delete all their data.

---

## 11. How we test it

1. **Calculations:** automatic tests check the calorie, protein and water maths against worked examples.
2. **Food list:** every item is checked against its published source.
3. **Dietitian review** of the targets, the feedback messages and the suggestions.
4. **Logging speed:** riders try logging real meals; aim for under 10 seconds each.
5. **Real days:** a few people use it for a week and say whether the targets and feedback feel right.

### Good enough for the pilot (to be agreed)
- Calculations match the worked examples exactly.
- 9 out of 10 real meals can be logged from the list or quick add.
- Median logging time under 10 seconds.

---

## 12. Open questions

1. Who is the **dietitian or nutrition expert** who will set the targets and check the wording?
2. Which **published food tables** should the food list use for South Asian and Arab dishes?
3. Is the **daily score split** (35 / 15 / 25 / 25) right?
4. How long should the **meal gap** be before a reminder: 5, 6 or 7 hours?
5. Should users be able to set **weight goals** in version 1, or only later?
