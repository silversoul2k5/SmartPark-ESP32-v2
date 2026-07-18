# SmartPark — Web Dashboard + Cloud Integration

> This file covers the website specifically. If you got here from the full
> project zip, start at the top-level `README.md` instead — it covers all
> three pieces (ESP32, Android app, website) and how they connect.

Two ways to run this, both free:

- **Demo Mode** — fully simulated, works offline, no setup. This is what you had before.
- **Live Mode** — reads real data from your ESP32, relayed through the SmartPark Android
  app over Bluetooth (unchanged), then pushed to a free Firebase Realtime Database that
  this website (and anything else) can read.

The gate is only ever *controlled* locally, over Bluetooth, by the paired phone. The
cloud database is for **sharing status data**, not for remote-controlling hardware — the
website's Live Mode is intentionally read-only. See "Why read-only?" below.

## Architecture

```
ESP32 (ultrasonic sensor + servo gate)
   |  Bluetooth Classic (SerialPort) — local, no internet required
   v
SmartPark Android App  (unchanged control loop)
   |  HTTPS REST (new: CloudSync.java, using the app's existing OkHttp dependency)
   v
Firebase Realtime Database (free Spark plan)
   ^
   |  Firebase JS SDK, realtime listeners (new: Live Mode in index.html)
Website (this project) — read-only view
```

## What's inside this folder

```
website/
  index.html                 the website (Demo Mode + Live Mode)
  README.md                  this file
  TESTING.md                 full end-to-end test plan
```

The Android integration files (`CloudSync.java`, diffs, verify script) now live
in the top-level bundle, already applied to `smart-parking-ai/` — see the
top-level `README.md`.

---

## Part 1 — Firebase setup (~5 minutes, free)

1. Go to https://console.firebase.google.com -> **Add project** (Spark/free plan is enough).
2. **Build -> Realtime Database -> Create Database**. Pick a region close to you.
   Start in **test mode** for now — we'll lock it down in step 5.
3. Copy the database URL shown at the top of that page, e.g.
   `https://smartpark-xxxxx-default-rtdb.asia-southeast1.firebasedatabase.app`
   — you'll need this for **both** the website and the Android app.
4. **Project settings (gear icon) -> General -> Your apps -> Add app -> Web (`</>`)**.
   Register it (no hosting needed), then copy the `firebaseConfig` object it shows you.
5. Set database rules (**Realtime Database -> Rules**). Two options:

   **Quick/demo rules** — fine for a class project you'll run for a few days:
   ```json
   {
     "rules": {
       ".read": true,
       ".write": true
     }
   }
   ```

   **Slightly hardened** — recommended if this will sit live for longer. Enable
   **Anonymous** sign-in under **Build -> Authentication -> Sign-in method** first, then:
   ```json
   {
     "rules": {
       ".read": "auth != null",
       ".write": "auth != null"
     }
   }
   ```
   (The website's Live Mode and the Android app would each need a couple of lines calling
   `signInAnonymously()` before reading/writing — ask if you want this wired in too.)

That's the whole cloud setup. No credit card, no servers to manage.

## Part 2 — Website

Open `index.html`, find `FIREBASE_CONFIG` near the top of the `<script>` block, and paste
in the values from step 4:

```js
const FIREBASE_CONFIG = {
  apiKey: "AIza...",
  authDomain: "smartpark-xxxxx.firebaseapp.com",
  databaseURL: "https://smartpark-xxxxx-default-rtdb.asia-southeast1.firebasedatabase.app",
  projectId: "smartpark-xxxxx"
};
```

Save, reload, click **Live Mode**. It'll say "waiting for the app to publish data" until
you complete Part 3.

This config is safe to leave in the page's source — it identifies your project, it isn't
a secret. Your database rules (step 5) are what actually control access.

## Part 3 — Android app

The app's Bluetooth handling, Gemini assistant, and mini-map are untouched. The
only addition is an outward push to the cloud, on a background thread, after
every dashboard update the app already does — so a flaky or absent internet
connection never affects local gate control.

**In this bundle, this is already done for you** — `smart-parking-ai/` has
`CloudSync.java` added, the two small diffs applied, and `local.properties`
pre-filled with your Firebase URL. Open `smart-parking-ai/` in Android Studio,
add your own `GEMINI_API_KEY` to `local.properties` (only needed for the voice
assistant), and run it. `smart-parking-ai/verify-setup.sh` will confirm all of
the above if you want to double-check.

If you're instead applying this to a *different* copy of the app by hand, the
diffs and instructions for that are in the top-level `integration-notes/`
folder.

That's it — pair the app to the ESP32 like before, and the website's Live Mode
should start showing real data within a couple of seconds.

## Data written to Firebase

```
/smartpark/live
  gateOpen: boolean
  bluetoothConnected: boolean
  updatedAt: <ms epoch>
  slots:
    A1: { occupied: boolean, since: <ms epoch or null> }
    ... (more slot ids automatically once you wire up more sensors)

/smartpark/events/<auto-id>
  type: "vehicle_in" | "vehicle_out" | "gate_open" | "gate_close"
  ts: <ms epoch>
  slotId?: string
  durationMs?: number
  meta?: string   ("sensor" | "bluetooth")
```

The website's slot map, stats, chart, and event log are all driven by whatever is
actually in this tree — with one sensor connected you'll see one slot; the layout
doesn't need any code changes as you add more.

## Why read-only?

The ESP32 only listens for commands over Bluetooth from the paired phone — there's no
listener for cloud commands on the hardware side. Making the website able to "open the
gate" would mean the app polling Firebase for pending commands and relaying them over
Bluetooth, which is a reasonable future extension but isn't built here, since it wasn't
part of what was asked for and it adds real complexity (command acknowledgement, race
conditions with two control surfaces). Today: **Bluetooth commands, cloud observes.**

## Why Firebase specifically

Free tier is generous for a student project (1GB stored, 10GB/month transfer), it has
first-class SDKs for both Android and plain JS with no build step, and Realtime
Database's data model (one big JSON tree with live listeners) maps almost exactly onto
the state shape this dashboard already used for Demo Mode — which is why Live Mode
could reuse nearly all of the existing rendering code unchanged.

## For your paper

This is a genuine three-tier architecture (edge -> mobile gateway -> cloud -> web
client) built on free-tier infrastructure, which is worth stating explicitly — it's a
more complete systems answer than most of the papers in your literature survey, several
of which stop at "cloud integration" as future work without specifying a topology. The
read-only boundary between cloud and hardware control is a deliberate safety/architecture
decision worth a sentence in your methodology, not just an omission.
