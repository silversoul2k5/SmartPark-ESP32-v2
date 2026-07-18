# SmartPark — End-to-End Testing Plan

Tests the full chain: ESP32 sensor/gate -> Bluetooth -> Android app -> Firebase -> website.

Test in this order. Each phase isolates one link in the chain, so if something's
wrong, you'll know which link broke instead of guessing across the whole system.

## Phase 0 — Before you touch hardware

- [ ] `bash android-integration/verify-setup.sh` (from inside `smart-parking-ai/`) reports 0 failures.
- [ ] The app builds and installs (Android Studio: **Build -> Build Bundle(s)/APK(s) -> Build APK(s)**,
      or `./gradlew assembleDebug` from `smart-parking-ai/`, then install the APK from
      `app/build/outputs/apk/debug/`).
- [ ] `index.html`'s `FIREBASE_CONFIG` is filled in (it already is in the copy from this chat).
- [ ] Firebase Realtime Database rules are set (open `.read`/`.write: true` is fine for this test session).

## Phase 1 — Power on the hardware

1. Power the ESP32. 
2. On the phone, open Bluetooth settings and confirm a device named **ESP32_Parking** is
   visible/paired. If it's not visible at all, the firmware isn't running or the ESP32's
   Bluetooth didn't initialize — check the serial monitor before going further.

## Phase 2 — App <-> ESP32 (Bluetooth only, no internet involved yet)

1. Install the APK, open the SmartPark app.
2. On the device list screen, select **ESP32_Parking** and connect.
3. You should land on the dashboard screen showing a **Connected** status, a gate
   state (open/closed), and the current slot state — all driven purely by Bluetooth.
4. **Turn the phone's WiFi and mobile data off here and confirm this screen still
   works** — gate button taps should still move the physical gate. This proves the
   local control path doesn't depend on the internet, which is the whole point of
   keeping Bluetooth local. Turn data back on before continuing.

If this phase doesn't work, stop here — nothing past this point (cloud, website)
can work until Bluetooth is solid, since the app is the only bridge between the two.

## Phase 3 — App -> Cloud (isolate this before blaming the website)

1. With the app still connected, open the [Firebase console](https://console.firebase.google.com)
   -> your project -> **Realtime Database** -> **Data** tab.
2. You should see a `smartpark` node appear, containing `live` (current state) and
   `events` (a growing log). If you watch this while triggering things in the app,
   values should update within a second or two of each app-side change.
3. If `smartpark/live` never appears: check `local.properties` has the right
   `FIREBASE_DB_URL` and that the phone has internet access. `CloudSync` fails
   silently on network errors by design (so a bad connection never blocks the
   gate), which means a typo here won't crash the app — it'll just never show up
   in Firebase. This is the most likely failure point on first setup.

## Phase 4 — Cloud -> Website

1. Open `index.html` in a browser (double-click, or serve locally — see README if
   you need microphone/voice input too).
2. Click **Live** in the mode toggle near the top.
3. It should say it's connected and reflect whatever `/smartpark/live` currently
   holds from Phase 3 — if Phase 3 showed data, this should show the same data
   within a second or two, no page reload needed (it's a live listener, not polling).

## Phase 5 — Full chain: sensor trigger

1. With the app connected (Phase 2) and the website in Live Mode (Phase 4) both open
   side by side, place an object in front of the ultrasonic sensor.
2. **Expected, in order:**
   - The ESP32 sends an updated `SLOTS:` / `PARKING:` line over Bluetooth.
   - The app's own mini-map flips that slot to occupied — this should feel
     immediate (it's a direct Bluetooth read).
   - A second or two later, the website's slot card flips to occupied too, and a
     new "occupied" line appears at the top of its event log.
3. Remove the object. The slot should flip back to free on both the app and the
   website, and the website's event log should show a "vacated" entry with a
   duration (however long the object was in front of the sensor).

## Phase 6 — Full chain: gate control

**Manual button first:**
1. Tap the gate control button in the app.
2. Expected: the physical gate/servo moves, the app's own gate status updates,
   and — within a second or two — the website's gate pill switches to OPEN and a
   `gate_open` event appears in its log.
3. Close it again the same way and confirm the reverse.

**Then voice:**
1. Use the app's voice/mic control and ask it to open the gate (however you've
   been phrasing it while testing the Gemini assistant — the important thing here
   isn't the exact wording, it's confirming the *result* matches the manual-button
   case).
2. Expected: same chain as the manual button, plus the event's `meta` field in
   Firebase (visible in the console's Data tab) should distinguish how it was
   triggered.

## What "working" looks like at the end

- Phase 2 proves local control survives no internet.
- Phase 3 proves the app is the only thing that needs to reach the internet.
- Phases 5–6 prove the full chain end-to-end, with the app updating first and the
  website following a beat later — that lag is expected and fine; it's one HTTPS
  round trip, not a bug.

## Quick troubleshooting

| Symptom | Likely cause |
|---|---|
| App never shows "Connected" | Bluetooth pairing issue — unrelated to anything in this chat's changes |
| App works, Firebase console never updates | Check `local.properties` FIREBASE_DB_URL; check phone has internet; re-run `verify-setup.sh` |
| Firebase updates, website Live Mode doesn't | Check `FIREBASE_CONFIG` in `index.html`; open the browser console for errors; confirm database rules allow reads |
| Everything works but feels slow | Normal — allow 1–3s for the Bluetooth-to-cloud-to-browser round trip |
