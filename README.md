# 🚗 SmartPark-ESP32  
### AI-Powered IoT Parking Lot System with Bluetooth App & Voice Assistant
<img width="640" height="482" alt="image" src="https://github.com/user-attachments/assets/a60267c9-7bda-4a50-92f6-5e608644e27c" />

---

## 📊 Project Summary

| Category | Details |
|----------|--------|
| 📌 Description | Smart parking system using ESP32 with AI voice assistant and real-time app |
| 🎯 Use Case | Shopping malls / smart parking |
| ⚙️ Controller | ESP32 |
| 📱 App | Java |
| 🤖 AI | Gemini Voice Assistant |
| 🔗 Communication | Bluetooth |

---

## ⚙️ Features

| Feature | Description |
|--------|------------|
| 🚪 Automatic Gate | Opens when vehicle detected |
| 📡 Slot Detection | Ultrasonic sensor-based |
| 🚦 LED Indicator | Red = Occupied, Green = Available |
| 📱 App Control | Manual gate control |
| 🗺️ Mini Map | Real-time parking layout updates |
| 🎤 Voice Assistant | Control system using voice |
| 🤖 Gemini AI | Understands natural language |
| 🔄 Real-Time Sync | Hardware + App sync |

---

## 🤖 AI Voice Assistant (Gemini Integration)

| Capability | Description |
|-----------|------------|
| 🧠 Natural Language | Understands complex sentences |
| 🚪 Smart Gate Control | Opens/closes gate automatically |
| 📊 Status Response | Gives live parking status |
| 📍 Context Awareness | Responds based on user situation |

### 🗣️ Example Commands

| Command | Action |
|--------|--------|
| "I am in front of the parking lot" | Opens gate + shows status |
| "I just left the parking lot" | Closes gate |
| "Is parking available?" | Returns slot status |
| "Open the gate" | Manual open |

---

## 🗺️ Real-Time Parking Mini Map

| Feature | Description |
|--------|------------|
| 🧭 Layout View | Shows parking slots |
| 🟢 Green | Available |
| 🔴 Red | Occupied |
| 🔄 Live Update | Updates instantly |
| 📡 Sync | ESP32 → App |

---

## 🔧 Hardware + Connections

| Component | Connection |
|----------|------------|
| Ultrasonic Sensor 1 VCC | 5V |
| Ultrasonic Sensor 1 GND | GND |
| Sensor 1 TRIG | GPIO 5 |
| Sensor 1 ECHO | GPIO 18 (via voltage divider) |
| Ultrasonic Sensor 2 VCC | 5V |
| Ultrasonic Sensor 2 GND | GND |
| Sensor 2 TRIG | GPIO 32 |
| Sensor 2 ECHO | GPIO 33 (via its own, identical voltage divider) |
| Servo Signal | GPIO 13 |
| Servo VCC | 5V (external recommended) |
| Servo GND | GND |
| LED Common (Anode) | 5V |
| LED Red | GPIO 25 via 220Ω |
| LED Green | GPIO 26 via 220Ω |

The two sensors are independent — each watches one bay. The shared red/green
LED pair is a lot-level vacancy indicator (green while at least one of the
two monitored bays is free, red once both are occupied), not a per-bay
readout; wire a second LED pair yourself if you want one indicator per bay.

---

## 🔌 Voltage Divider

Wire **one of these per sensor** (so two in total — do not share a single
divider between both ECHO lines):

| From | To |
|-----|----|
| ECHO → 1kΩ → | ESP32 GPIO |
| Same GPIO → 2kΩ → | GND |

Sensor 1's ECHO goes through its divider to GPIO 18; sensor 2's ECHO goes
through an identical divider to GPIO 33.

---

## 📡 Bluetooth Communication

| Action / Message | Data |
|------|------|
| Open Gate (app → ESP32) | `1` |
| Close Gate (app → ESP32) | `0` |
| Gate status (ESP32 → app) | `GATE:OPEN` or `GATE:CLOSED` |
| Lot status (ESP32 → app) | `PARKING:FULL` or `PARKING:AVAILABLE` |
| Per-bay status (ESP32 → app) | `SLOTS:XY` — one char per sensor, `0`=free `1`=occupied, in sensor order (sensor 1 first) |
| Per-bay distance, cm (ESP32 → app) | `DIST:x,y` — same order as `SLOTS:`, `-1` if a sensor got no echo back |

---

## 📱 SmartPark Mobile App – UI & Screenshots

<table>
  <tr>
    <td><img src="https://github.com/user-attachments/assets/e978c16e-72da-4f3f-816b-8548cf64896e" width="250"/></td>
    <td><img src="https://github.com/user-attachments/assets/bdca32cf-332a-4349-bdf3-e0653ec425f1" width="250"/></td>
  </tr>
  <tr>
    <td><img src="https://github.com/user-attachments/assets/92b56b2f-9e48-4d96-b857-46f626d26883" width="250"/></td>
    <td><img src="https://github.com/user-attachments/assets/add76d6a-8c58-4bce-a4dd-eea4c0cc4817" width="250"/></td>
  </tr>
</table>



---

## 📂 Project Files

| File | Description |
|------|------------|
| ESP32_Code/ | Microcontroller code |
| App/ | Mobile application |
| Circuit_Diagram/ | Wiring |
| Docs/ | Report |

---

## 📚 Reference (Bluetooth Testing Tool)

| Tool | Link |
|------|------|
| Serial Bluetooth Terminal | https://play.google.com/store/apps/details?id=de.kai_morich.serial_bluetooth_terminal |
| Source Code | https://github.com/kai-morich/SimpleBluetoothLeTerminal |

---

## 🚀 How to Run

| Step | Action |
|-----|-------|
| 1 | Upload ESP32 code |
| 2 | Power ESP32 |
| 3 | Pair Bluetooth → ESP32_Parking |
| 4 | Open app |
| 5 | Use buttons or voice assistant |

(Just open folder "smart-parking-ai" on android studio sync then run it )
---

⭐ <b>Star the repo</b> if you like this project!

</p>

## 👨‍💻 Authors

- Arjun C  

---

## 📄 License

Educational use only.
