# Crash detection: design spec (version 1 prototype)

Status: **draft for review**, 17 December 2026

This document says, in plain words, how the app's crash detection should work. Crash detection is part of **Rider mode**, the safety features for delivery riders inside a health and nutrition app. The nutrition and health core has its own specs: `nutrition-spec.md` and `band-and-health-spec.md`. The code follows it. If something here is wrong, change it here first.

---

## 1. What this step covers

**In:** crash detection using the **phone only** (its motion sensors and GPS), the "Are you OK?" countdown, the emergency text with live location, a manual SOS button, and a log of everything that happens.

**Not yet:** the Polar Loop band, heart rate, heat alerts, food and water, sending alerts to a delivery platform, and a server for sending texts. The design leaves room for the band (section 9).

**The phone is mounted on the bike** (handlebar mount), as most riders already do for navigation. If it is in a pocket instead, detection still works but is less reliable.

---

## 2. When it runs

- Crash detection runs only in **Rider mode**. The rider taps **Start shift**, and it runs until they tap **End shift**.
- While on shift, Android shows a small permanent notice: "Rider Safety is on". This keeps the app running in the background.
- Before a shift can start, the app checks it has what it needs: location, motion sensors, permission to send texts, at least one emergency contact, and battery saving turned off for this app. If anything is missing, it explains what and why in simple words.
- Location is only recorded **during a shift**.

---

## 3. What the phone measures

| Signal | From | Rate | Used for |
|---|---|---|---|
| Acceleration (jolts) | Phone accelerometer | about 50 to 100 times a second | Spotting the impact |
| Rotation (spinning) | Phone gyroscope | about 50 to 100 times a second | Spotting a tumble |
| Which way the phone is facing | Phone sensors combined | continuous | Bike lying on its side |
| Speed and location | Phone GPS | about once a second | Sudden stop, then staying stopped; location for the alert |
| GPS accuracy | Phone GPS | about once a second | Ignoring bad speed readings in tunnels and between tall buildings |

---

## 4. How a crash is detected

A crash is decided in **three stages**. Each stage adds points to a **crash score**. Only a high enough score starts the countdown. This is more reliable than needing every condition to be true, because in real crashes something always fails (GPS drops out, the phone flies off).

### Stage 1: Trigger (something sudden happened)

Any **one** of these starts a check:
- **A big jolt:** a spike in acceleration far bigger than potholes, speed bumps or hard braking.
- **A tumble:** very fast spinning of the phone.
- **A sudden stop:** speed lost much faster than normal hard braking, when the rider was moving above walking pace just before.

If the rider was not moving for the last 30 seconds (parked, waiting at a restaurant), jolts and stops do **not** trigger a check. A dropped phone at a pickup should not cause an alert.

### Stage 2: Confirm (next 10 seconds)

Points are added for each of these:
- Speed stays near zero (only counted when GPS accuracy is good).
- The phone stays **tipped over**, as if the bike is lying on its side.
- Almost no normal movement: no riding vibration, no walking, no picking up the phone.

### Stage 3: Check the rider (next 30 seconds)

- More points if there is still little or no movement.
- Points are **taken away** if the rider is clearly fine: the phone is picked up and used, the bike stands upright again, or riding resumes.

If the total score passes the threshold, the **countdown** starts (section 5). If not, nothing happens on screen, but the event is still logged (section 7), so we can learn from near misses and false triggers.

### Starting values

The exact numbers (how big a jolt, how fast a stop, how many points) are **not guessed here**. They start at cautious values in one settings file and are **set from test data** (section 8). The app shows them on a hidden "tuning" screen so they can be adjusted without rewriting code.

---

## 5. The countdown

When the score passes the threshold:
1. The phone **wakes the screen**, **vibrates as strongly as it can**, and plays a **loud alarm, even if the phone is on silent**.
2. A voice says, in the rider's language: "Are you OK? Tap I'm OK to cancel."
3. The screen shows a **30-second countdown** and two large buttons:
   - **I'm OK** (cancels, nothing is sent)
   - **Get help now** (sends the alert immediately)
4. If nobody taps anything in 30 seconds, the **alert is sent** (section 6).

The countdown can be cancelled from the lock screen without unlocking the phone.

**Why the phone and not the band:** the Polar Loop has no vibration motor, so the phone does all the alerting. Riders may not hear it under a helmet in traffic. If they do not respond, the alert goes out anyway, which is the safe side.

---

## 6. The alert

**Who gets it:** up to 3 emergency contacts the rider chooses. In the prototype, **only a test number**.

**How:** a text message (SMS) sent from the rider's phone. No internet needed.

**What it says** (in English, plus the rider's own language):

> Rider Safety alert: [Rider name] may have crashed at 18:05. Location: [map link]. Speed before: 42 km/h. Phone battery: 63%. Call them now. If no answer, call 998 (ambulance).

**Follow-up:** if the phone moves afterwards (for example, someone takes the rider to a clinic), an updated location text is sent every 2 minutes for 20 minutes.

**On the rider's screen after sending:** "Help has been alerted", with big buttons to **call 998** (ambulance), **call 999** (police) and **call my emergency contact**.

**The app does not call 998 or 999 by itself.** An automatic call from an unconfirmed crash could waste emergency services' time. A person (the rider or the contact) makes that call. This can be revisited once the false-alarm rate is proven low.

**If there is no signal:** the text waits and retries every 15 seconds until it sends, and the screen says so.

---

## 7. Manual SOS

- A large **SOS** button on the main screen. **Press and hold for 3 seconds** to send the same alert, with no countdown.
- Holding (not tapping) stops accidental presses in a pocket.

---

## 8. What gets logged

Everything stays **on the phone** and can be exported as a spreadsheet (CSV) for tuning.

- **Every trigger**, even ones that did not reach the countdown: time, place, which stage it reached, the score, and the outcome (ignored, cancelled with I'm OK, sent, or sent with Get help now).
- **60 seconds of sensor data before and after** each trigger, so we can replay exactly what happened.
- **Shift summary:** start and end time, riding time, distance.

No health data is logged in this step. Nothing is sent to any server.

---

## 9. Room for the band (later step)

When the Polar Loop is connected, it adds **extra points** to the crash score. It never replaces the phone's checks.

- **Wrist jolt** at the same moment as the phone's jolt (the band's accelerometer tops out at 8 G, so a hard crash reads as "maxed out").
- **Rider thrown clear:** the band's Bluetooth signal to the phone suddenly weakens, as if the rider ended up away from the bike.
- **Heart rate after the crash:** used to judge how serious it might be, not to detect the crash.
- **Band still worn:** whether the band is on the wrist, so missing data is not mistaken for "fine".

Skin temperature is **not** used for crashes. It is for the heat alerts.

---

## 10. Things that can go wrong, and what the app does

| Problem | What the app does |
|---|---|
| Android tries to close the app to save battery | The "on shift" notice keeps it running. Setup asks the rider to turn off battery saving for this app. |
| GPS lost (tunnel, tall buildings) | Speed is ignored when accuracy is poor. Motion sensors still work. |
| Phone falls out of the mount but the rider is fine | The countdown starts. The rider taps I'm OK. The event is logged. |
| Phone battery below 15% | Warns the rider once. Detection keeps running. |
| No mobile signal | The alert retries until it sends. |
| App crashes or the phone restarts mid-shift | The app restarts itself and resumes the shift. |

---

## 11. How we test it

1. **At the desk:** replay recorded sensor files in the Android emulator, including fake crashes, to check the logic.
2. **Drop tests:** drop the phone (in its mount on a loose handlebar) onto a soft surface from different heights.
3. **Tip-over tests:** with the bike **stationary and switched off**, tip it onto padding with the phone mounted.
4. **Padded dummy:** a dummy wearing the band (later) thrown or dropped, to record what a body impact looks like.
5. **Normal riding:** 1 to 2 weeks of ordinary delivery rides with logging on, to record potholes, speed bumps, hard braking, kickstands and dropped phones.

**No one crashes on purpose. Ever.**

### Good enough for the pilot (to be agreed)

- **Catches every simulated crash** from tests 2 to 4 within 60 seconds.
- **Countdowns from false alarms: fewer than 1 per 10 hours of riding.** More than that and riders will switch it off.
- **Alerts actually sent by mistake: none.** False alarms must always be cancellable in time.

---

## 12. Open questions

1. Is **30 seconds** the right countdown? Shorter gets help faster; longer gives a dazed rider more time.
2. **Up to 3 emergency contacts**: enough? Should the delivery centre running the pilot be one of them?
3. Is the **alert wording** right? Which languages should the text be in?
4. Should the app **ever call 998 automatically**, for example if the rider has not moved for 5 minutes after the alert?
5. Is **"fewer than 1 false countdown per 10 riding hours"** the right target?
