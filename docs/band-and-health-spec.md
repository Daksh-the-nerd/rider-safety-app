# Band and health features: design spec (version 1)

Status: **draft for review**, 17 December 2026

This document says, in plain words, how the app uses the Polar Loop band and how the health features should work. The code follows it. If something here is wrong, change it here first. Nutrition and the daily score have their own spec: `nutrition-spec.md`. Crash detection, part of Rider mode, has its own spec: `crash-detection-spec.md`.

**All alerts in this spec are wellness guidance, not medical advice.** The app says "you may be at risk", never "you are about to faint" or "you have heat stroke". Doctors set every threshold before riders use it.

---

## 1. What this covers

**In:**
1. Connecting the band and reading its data.
2. Effort: how hard the body is working.
3. Heat-strain alerts.
4. Overexhaustion alerts.
5. Tiredness over a long shift.
6. Knowing the band is worn and the data is real.
7. The numbers the food, water and daily score features take from all of this.

**Not here:** nutrition, water logging and the daily score (`nutrition-spec.md`), crash detection (`crash-detection-spec.md`), the map, and mental health (version 2).

---

## 2. The band

**Polar Loop**, connected to the phone over Bluetooth with the Polar BLE SDK.

What it gives us:

| Signal | Used for |
|---|---|
| Heart rate, live | Effort, overexhaustion, heat strain, crash severity |
| Beat-to-beat intervals (for HRV) | Tiredness over the shift |
| Skin temperature (SDK only) | Heat strain |
| Accelerometer (wrist movement) | Activity and steps, crash support |
| Whether it is on the wrist | Knowing the data is real |
| Bluetooth signal strength | Crash support (rider thrown clear) |
| Battery level | Warning the rider to charge |

What it does **not** have: vibration, GPS, blood oxygen, sweat sensing. All alerts come from the phone. Speed, distance and location come from the phone.

### Connection rules
- **Pairing** happens once, in setup: the rider taps "Connect band" and holds the band near the phone.
- During a shift the app **stays connected** and **reconnects by itself** if the link drops.
- If the band is disconnected for more than **2 minutes**, the phone says once: "Band not connected. Health alerts are paused." Crash detection keeps working with the phone alone.
- The rider sees a small status line: band connected, band battery, and when the last reading arrived.

### Pretend band (for building and testing)
Until real bands are bought, a **pretend band** feeds the app realistic data through the same connection code. It has ready-made scenarios:
- a normal 12-hour shift
- a hot afternoon with rising heart rate and skin temperature
- overexhaustion (heart rate high for a long time)
- the band slipping off mid-shift
- a crash

The pretend band is only available in test builds, never in the version riders use.

---

## 3. Rider profile used here

Entered once in setup and editable later. All optional fields say why they are asked.

- **Required:** age, sex, weight, height.
- **Optional, private:** past medical conditions, medicines (some raise heat risk), past heat illness or fainting.
- **Measured by the band over the first few shifts:** resting heart rate.
- **Estimated, then refined:** maximum heart rate (from age at first, then from the highest values the band sees).

Nothing in the profile leaves the phone.

---

## 4. Effort score

**What it is:** a number from 0 to 100, updated every minute, showing how hard the rider's body is working right now.

**Inputs:**
- **Heart rate**, compared with this rider's own resting and maximum heart rate. This is the main input, because it shows what the body is actually doing.
- **Speed and distance** from the phone, adjusted for vehicle type (motorbike for now).
- **Heat and humidity** from the weather service (heat index): the same heart rate in 45 °C heat counts as more strain.
- **Past conditions and medicines** from the profile lower the safe limit.

**Shown to the rider:** as a simple colour (green, yellow, red) on the main screen, never as a number while riding.

**Used by:** overexhaustion alerts, food and water targets, and the daily score.

---

## 5. Heat-strain alert

**When:** all of these together, for several minutes:
- the **heat index** is high (from the weather service), **and**
- **heart rate is high** for this rider, **and**
- **skin temperature is rising** compared with the rider's own normal for that shift.

Skin temperature on its own is never enough: it changes with sun, wind and sleeves. It only adds weight when the other two are also true.

**What happens:**
1. **Warning:** the phone vibrates in the "heat" pattern and a voice says, in the rider's language: "You may be overheating. Find shade and drink water when you can."
2. If nothing improves in **15 minutes**, a **stronger warning**: "Your body is under heat strain. Pull over and rest in the shade now."
3. When readings come back down, a short "Well done, readings are back to normal."

**Quiet rules:** at most one warning every 15 minutes, and none while the phone shows the rider is moving fast (spoken alerts only, nothing to read). Voice goes through earphones if connected.

**Season:** heat alerts work all year, but are tested properly in **June**, when the heat is real.

---

## 6. Overexhaustion alert

**When:** heart rate stays **near this rider's upper limit for too long**, or the effort score stays red for too long, with or without heat.

**What happens:**
1. "You've been working very hard. Take a short break when you can."
2. If it continues: "Pull over and rest now."

**Fainting:** the app does not claim to predict fainting. If heart rate is very high and then drops suddenly while the rider stops moving, that is handled as a possible collapse by the **crash detection** countdown (same "Are you OK?" flow).

---

## 7. Tiredness over a long shift

**HRV** (the tiny variation between heartbeats) tends to fall as strain and fatigue build.

- The app tracks the rider's HRV **during stops and slow periods**, when readings are cleanest.
- If HRV falls well below this rider's normal and stays there, the app suggests once: "You may be getting tired. A 10-minute break helps."
- This is a **gentle suggestion only**, never an urgent alert, because HRV is easily disturbed.

---

## 8. Knowing the data is real

- **Wear check:** if the band reports it is off the wrist, readings are marked "not worn" and **no health alert uses them**. Missing data is never read as "the rider is fine".
- **Bad readings:** heart-rate readings during violent movement are ignored; values outside human limits are thrown away.
- **Band battery:** a warning at 20%, and a reminder at the end of a shift to charge it.

---

## 9. Numbers passed to other features

| Number | Worked out from | Used by |
|---|---|---|
| Calories burned this shift | Heart rate and movement | Food target |
| Resting calories | Weight, height, age, sex (Mifflin–St Jeor formula) | Food target |
| Sweat loss estimate | Effort, heat and humidity | Water target (hot days only) |
| Time in each effort colour | Effort score | Daily score |
| Breaks taken after a suggestion | Alerts and phone speed | Daily score |

The food and water targets and the daily score are defined in `nutrition-spec.md`; this spec only defines the numbers they receive.

---

## 10. What gets logged

On the phone only, exportable as a spreadsheet (CSV) for tuning and doctors' review:
- every reading from the band, once a minute (raw data around alerts kept at full detail)
- every alert: time, type, the readings that caused it, and whether the rider stopped afterwards
- band connection drops and "not worn" periods

---

## 11. Thresholds and who sets them

No health threshold is guessed in code. All of them live in **one settings file**, shown on a hidden tuning screen.

| Threshold | Set by |
|---|---|
| How high heart rate counts as "high" for each rider | Doctors, as a share of the rider's own range |
| Heat index level that counts as "high" | Doctors, using published heat-safety guidance |
| How fast a skin-temperature rise counts | Pilot data, checked by doctors |
| How long counts as "too long" for overexhaustion | Doctors |
| How far HRV must fall to suggest a break | Pilot data |
| Medicines and conditions that lower the limits | Doctors |

Until doctors set them, the app uses **cautious placeholder values in test builds only**.

---

## 12. How we test it

1. **At the desk:** the pretend band's scenarios, run through every alert, in the emulator.
2. **With a real band:** check that heart rate, HRV and skin temperature stream live, how often skin temperature updates, and battery life over a 12-hour shift of streaming.
3. **Normal riding:** 1 to 2 weeks with logging on, to learn each rider's normal ranges.
4. **Doctors review** the logged alerts: were they sensible, too many, too few?
5. **Summer test in June** for heat strain.

### Good enough for the pilot (to be agreed)
- Every pretend-band scenario triggers the right alert, and only that alert.
- **No more than 2 health alerts per shift** on an ordinary day, or riders will ignore them.
- Band stays connected for **at least 95% of shift time**.

---

## 13. Open questions

1. Should heat and overexhaustion alerts also suggest the **nearest rest or shade spot** from the map?
2. Is **one warning every 15 minutes** the right limit?
3. Should riders be able to **turn off** individual health alerts, or only lower how often they come?
4. Which **doctors** will set the thresholds, and when?
5. Should the end-of-shift summary show heart rate and skin temperature, or only the simple colours?
