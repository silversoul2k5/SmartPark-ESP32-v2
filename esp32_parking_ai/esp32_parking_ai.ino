#include <BluetoothSerial.h>
#include <ESP32Servo.h>

BluetoothSerial SerialBT;
Servo gateServo;

// Pins — sensor 1 keeps its original wiring (unchanged from the single
// sensor build). Sensor 2 is new: wire it exactly the same way (TRIG
// straight from the ESP32, ECHO through the same 1k/2k voltage divider
// used for sensor 1, since ECHO idles at 5V and the ESP32's GPIOs are
// only 3.3V tolerant).
#define TRIG_PIN_1 5
#define ECHO_PIN_1 18
#define TRIG_PIN_2 32
#define ECHO_PIN_2 33
#define SERVO_PIN 13
#define RED_LED 25
#define GREEN_LED 26

#define SLOT_COUNT 2

// Settings
#define OPEN_ANGLE 90
#define CLOSE_ANGLE 0
#define THRESHOLD_CM 15
#define SENSOR_INTERVAL_MS 200
#define STATUS_INTERVAL_MS 3000

const int TRIG_PINS[SLOT_COUNT] = { TRIG_PIN_1, TRIG_PIN_2 };
const int ECHO_PINS[SLOT_COUNT] = { ECHO_PIN_1, ECHO_PIN_2 };

// The Android app expects one character per slot in "SLOTS:" (0 = free,
// 1 = occupied), in this same wire-order — slot 0 first, slot 1 second.
bool slotOccupied[SLOT_COUNT] = { false, false };
long slotDistanceCm[SLOT_COUNT] = { -1, -1 };
bool gateOpen = false;
unsigned long lastSensorCheck = 0;
unsigned long lastStatusSend = 0;

void setup() {
  Serial.begin(115200);
  SerialBT.begin("ESP32_Parking");

  for (int i = 0; i < SLOT_COUNT; i++) {
    pinMode(TRIG_PINS[i], OUTPUT);
    pinMode(ECHO_PINS[i], INPUT);
  }
  pinMode(RED_LED, OUTPUT);
  pinMode(GREEN_LED, OUTPUT);

  gateServo.attach(SERVO_PIN);
  closeGate(false);

  updateLED();

  Serial.println("System Ready");
  sendFullStatus();
}

void loop() {
  handleBluetoothCommands();

  unsigned long now = millis();
  if (now - lastSensorCheck >= SENSOR_INTERVAL_MS) {
    lastSensorCheck = now;
    updateParkingState();
  }

  if (now - lastStatusSend >= STATUS_INTERVAL_MS) {
    lastStatusSend = now;
    sendFullStatus();
  }
}

void handleBluetoothCommands() {
  while (SerialBT.available()) {
    char cmd = SerialBT.read();

    if (cmd == '1') {
      openGate(true);
    } else if (cmd == '0') {
      closeGate(true);
    }
  }
}

void updateParkingState() {
  bool changed = false;

  for (int i = 0; i < SLOT_COUNT; i++) {
    long distance = getDistance(TRIG_PINS[i], ECHO_PINS[i]);
    slotDistanceCm[i] = distance;
    bool occupied = distance > 0 && distance < THRESHOLD_CM;
    if (occupied != slotOccupied[i]) {
      slotOccupied[i] = occupied;
      changed = true;
      Serial.print("Slot ");
      Serial.print(i);
      Serial.println(occupied ? " -> Occupied" : " -> Available");
    }
  }

  if (changed) {
    updateLED();
    sendParkingStatus();
  }
}

void openGate(bool notifyApp) {
  gateServo.write(OPEN_ANGLE);
  gateOpen = true;
  Serial.println("Gate Open");

  if (notifyApp) {
    sendGateStatus();
  }
}

void closeGate(bool notifyApp) {
  gateServo.write(CLOSE_ANGLE);
  gateOpen = false;
  Serial.println("Gate Close");

  if (notifyApp) {
    sendGateStatus();
  }
}

// This is a single shared vacancy indicator, not a per-slot readout:
// green while at least one monitored slot is free, red once every
// monitored slot is occupied. Wire a second LED pair (and extend this
// function) if you want a separate indicator per bay.
void updateLED() {
  bool anyFree = false;
  for (int i = 0; i < SLOT_COUNT; i++) {
    if (!slotOccupied[i]) {
      anyFree = true;
      break;
    }
  }
  if (anyFree) {
    digitalWrite(RED_LED, HIGH);    // OFF
    digitalWrite(GREEN_LED, LOW);   // ON  (common-anode LEDs)
  } else {
    digitalWrite(RED_LED, LOW);     // ON
    digitalWrite(GREEN_LED, HIGH);  // OFF
  }
}

void sendFullStatus() {
  sendGateStatus();
  sendParkingStatus();
}

void sendGateStatus() {
  if (gateOpen) {
    SerialBT.println("GATE:OPEN");
    Serial.println("BT -> GATE:OPEN");
  } else {
    SerialBT.println("GATE:CLOSED");
    Serial.println("BT -> GATE:CLOSED");
  }
}

void sendParkingStatus() {
  bool allFull = true;
  String slotsLine = "SLOTS:";
  String distLine = "DIST:";

  for (int i = 0; i < SLOT_COUNT; i++) {
    slotsLine += slotOccupied[i] ? "1" : "0";
    if (!slotOccupied[i]) {
      allFull = false;
    }
    if (i > 0) {
      distLine += ",";
    }
    distLine += String(slotDistanceCm[i]);
  }

  SerialBT.println(allFull ? "PARKING:FULL" : "PARKING:AVAILABLE");
  SerialBT.println(slotsLine);
  SerialBT.println(distLine);

  Serial.println("BT -> " + slotsLine);
  Serial.println("BT -> " + distLine);
}

// Returns distance in cm, or -1 if the sensor didn't hear an echo back
// in time (out of range / nothing reflecting the pulse).
long getDistance(int trigPin, int echoPin) {
  digitalWrite(trigPin, LOW);
  delayMicroseconds(2);

  digitalWrite(trigPin, HIGH);
  delayMicroseconds(10);
  digitalWrite(trigPin, LOW);

  long duration = pulseIn(echoPin, HIGH, 25000);
  if (duration == 0) {
    return -1;
  }

  return duration * 0.034 / 2;
}
