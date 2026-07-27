package de.kai_morich.simple_bluetooth_terminal;

import android.util.Log;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * Direct Firebase Realtime Database Synchronization Class.
 * Pushes live parking lot states (slots, gate position) and event history directly
 * to Firebase Realtime Database over HTTPS (Cellular 4G/5G, Wi-Fi, or any network).
 * 
 * The website only reads from Firebase Realtime Database, ensuring instant, zero-delay rendering.
 */
class CloudSync {

    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    private static final long HEARTBEAT_INTERVAL_MS = TimeUnit.MINUTES.toMillis(4);

    private static final String DEFAULT_FIREBASE_URL = "https://parking-lot-427b0-default-rtdb.asia-southeast1.firebasedatabase.app";

    private final String dbUrl;
    private final String apiKey;
    private final OkHttpClient httpClient = new OkHttpClient();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private String lastPushedFingerprint = null;
    private ParkingState.Snapshot lastSnapshot = null;
    private long lastPushedAtMillis = 0L;
    private volatile boolean lastPushFailed = false;

    CloudSync(String endpoint, String apiKey) {
        endpoint = (endpoint == null || endpoint.trim().isEmpty()) ? DEFAULT_FIREBASE_URL : endpoint.trim();
        
        // Normalize URL: remove trailing slashes or /api/ingest suffix if switching to direct Firebase
        if (endpoint.contains("firebaseio.com") || endpoint.contains("firebasedatabase.app")) {
            if (endpoint.endsWith("/")) {
                endpoint = endpoint.substring(0, endpoint.length() - 1);
            }
            this.dbUrl = endpoint;
        } else if (endpoint.toLowerCase().endsWith("/api/ingest") || endpoint.toLowerCase().endsWith("/api/ingest/")) {
            // Fallback to direct Firebase URL if endpoint was previously set to local Wi-Fi API
            this.dbUrl = DEFAULT_FIREBASE_URL;
        } else {
            this.dbUrl = endpoint.endsWith("/") ? endpoint.substring(0, endpoint.length() - 1) : endpoint;
        }

        this.apiKey = apiKey == null ? "" : apiKey.trim();
        Log.i("CloudSync", "Direct Firebase Database sync active. Target DB: " + this.dbUrl);
    }

    boolean isConfigured() {
        return !dbUrl.isEmpty();
    }

    void shutdown() {
        executor.shutdownNow();
    }

    /**
     * Pushes current state directly to Firebase Realtime Database.
     * Fires immediately on state change (car parks, car leaves, gate opens/closes)
     * or on a 4-minute heartbeat interval.
     */
    void syncIfNeeded(ParkingState.Snapshot snapshot) {
        if (!isConfigured() || !snapshot.isBluetoothConnected()) {
            return;
        }

        String fingerprint = fingerprintOf(snapshot);
        long now = System.currentTimeMillis();
        boolean changed = !fingerprint.equals(lastPushedFingerprint);
        boolean heartbeatDue = now - lastPushedAtMillis >= HEARTBEAT_INTERVAL_MS;

        if (!changed && !heartbeatDue && !lastPushFailed) {
            return;
        }

        JSONObject statePayload;
        List<JSONObject> eventPayloads = new ArrayList<>();

        try {
            statePayload = buildStatePayload(snapshot);
            if (changed && lastSnapshot != null) {
                eventPayloads = buildEventPayloads(lastSnapshot, snapshot);
            }
        } catch (Exception e) {
            Log.e("CloudSync", "Failed to build payload", e);
            return;
        }

        lastPushedFingerprint = fingerprint;
        lastSnapshot = snapshot;
        lastPushedAtMillis = now;

        pushDirectToFirebase(statePayload, eventPayloads);
    }

    private String fingerprintOf(ParkingState.Snapshot snapshot) {
        StringBuilder builder = new StringBuilder();
        for (ParkingState.SlotState slotState : snapshot.getSlots()) {
            builder.append(slotState.name()).append(',');
        }
        builder.append('|').append(snapshot.getGateState().name());
        return builder.toString();
    }

    private JSONObject buildStatePayload(ParkingState.Snapshot snapshot) throws Exception {
        JSONObject slotsJson = new JSONObject();
        List<ParkingState.SlotState> slots = snapshot.getSlots();
        for (int i = 0; i < slots.size(); i++) {
            ParkingState.SlotState state = slots.get(i);
            if (state == ParkingState.SlotState.UNKNOWN) {
                continue;
            }
            JSONObject slotJson = new JSONObject();
            slotJson.put("occupied", state == ParkingState.SlotState.OCCUPIED);
            Integer distanceCm = snapshot.getDistanceCm(i);
            if (distanceCm != null && distanceCm >= 0) {
                slotJson.put("distanceCm", (int) distanceCm);
            }
            slotsJson.put(String.valueOf(i), slotJson);
        }

        JSONObject payload = new JSONObject();
        if (slotsJson.length() > 0) {
            payload.put("slots", slotsJson);
        }
        if (snapshot.getGateState() != ParkingState.GateState.UNKNOWN) {
            payload.put("gate", snapshot.getGateState() == ParkingState.GateState.OPEN ? "OPEN" : "CLOSED");
        }

        // Firebase server timestamp directive
        JSONObject serverTimestamp = new JSONObject();
        serverTimestamp.put(".sv", "timestamp");
        payload.put("updatedAt", serverTimestamp);

        return payload;
    }

    private List<JSONObject> buildEventPayloads(ParkingState.Snapshot prev, ParkingState.Snapshot curr) throws Exception {
        List<JSONObject> events = new ArrayList<>();
        List<ParkingState.SlotState> prevSlots = prev.getSlots();
        List<ParkingState.SlotState> currSlots = curr.getSlots();

        for (int i = 0; i < currSlots.size(); i++) {
            ParkingState.SlotState cState = currSlots.get(i);
            ParkingState.SlotState pState = i < prevSlots.size() ? prevSlots.get(i) : ParkingState.SlotState.UNKNOWN;

            if (cState != ParkingState.SlotState.UNKNOWN && cState != pState) {
                JSONObject event = new JSONObject();
                event.put("type", cState == ParkingState.SlotState.OCCUPIED ? "slot_occupied" : "slot_free");
                event.put("slotIndex", i);
                Integer dist = curr.getDistanceCm(i);
                if (dist != null && dist >= 0) {
                    event.put("distanceCm", (int) dist);
                }
                JSONObject ts = new JSONObject();
                ts.put(".sv", "timestamp");
                event.put("timestamp", ts);
                events.add(event);
            }
        }

        if (curr.getGateState() != ParkingState.GateState.UNKNOWN && curr.getGateState() != prev.getGateState()) {
            JSONObject event = new JSONObject();
            event.put("type", curr.getGateState() == ParkingState.GateState.OPEN ? "gate_open" : "gate_close");
            JSONObject ts = new JSONObject();
            ts.put(".sv", "timestamp");
            event.put("timestamp", ts);
            events.add(event);
        }

        return events;
    }

    private void pushDirectToFirebase(JSONObject statePayload, List<JSONObject> eventPayloads) {
        executor.execute(() -> {
            try {
                // 1. Direct PUT write to /parkingLot.json
                String targetLotUrl = dbUrl + "/parkingLot.json";
                Request lotRequest = new Request.Builder()
                        .url(targetLotUrl)
                        .put(RequestBody.create(statePayload.toString(), JSON))
                        .build();

                try (Response response = httpClient.newCall(lotRequest).execute()) {
                    if (response.isSuccessful()) {
                        Log.i("CloudSync", "Direct Firebase update successful to /parkingLot.json");
                        lastPushFailed = false;
                    } else {
                        Log.e("CloudSync", "Direct Firebase update failed. HTTP " + response.code());
                        lastPushFailed = true;
                    }
                }

                // 2. Direct POST write for events to /events.json
                for (JSONObject eventPayload : eventPayloads) {
                    String targetEventsUrl = dbUrl + "/events.json";
                    Request eventRequest = new Request.Builder()
                            .url(targetEventsUrl)
                            .post(RequestBody.create(eventPayload.toString(), JSON))
                            .build();

                    try (Response response = httpClient.newCall(eventRequest).execute()) {
                        if (response.isSuccessful()) {
                            Log.i("CloudSync", "Event logged to Firebase /events.json");
                        }
                    }
                }
            } catch (Exception e) {
                Log.e("CloudSync", "Direct Firebase push failed", e);
                lastPushFailed = true;
            }
        });
    }
}
