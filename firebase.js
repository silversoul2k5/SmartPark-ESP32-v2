/**
 * @file firebase.js
 * @description Handles all Firebase Realtime Database interactions.
 * This includes initialization, configuration, and setting up real-time listeners
 * for various data points in the 'SmartPark' node.
 */

import { initializeApp } from "https://www.gstatic.com/firebasejs/10.12.2/firebase-app.js";
import { getDatabase, ref, onValue } from "https://www.gstatic.com/firebasejs/10.12.2/firebase-database.js";
import { updateState } from './state.js';
import { updateConnectionStatus } from './ui.js';

// --- IMPORTANT ---
// Replace this with your own Firebase project's configuration.
// This configuration is safe to be public on the client-side.
// Access is controlled by Firebase Security Rules, not by hiding this.
const firebaseConfig = {
    apiKey: "AIzaSyCSShDW-3H_Uqhjces0oIVSwXLzgQKMzU8", // Replace with your API Key
    authDomain: "parking-lot-427b0.firebaseapp.com", // Replace with your Auth Domain
    databaseURL: "https://parking-lot-427b0-default-rtdb.asia-southeast1.firebasedatabase.app", // Replace with your Database URL
    projectId: "parking-lot-427b0", // Replace with your Project ID
    storageBucket: "parking-lot-427b0.appspot.com",
    messagingSenderId: "480963920016",
    appId: "1:480963920016:web:2acf0b756fc9af7cb65815"
};

let db;

/**
 * Initializes the Firebase application and database connection.
 * Sets up a listener for the database connection state.
 */
function initFirebase() {
    try {
        const app = initializeApp(firebaseConfig);
        db = getDatabase(app);

        // Listen for connection status changes
        const connectedRef = ref(db, ".info/connected");
        onValue(connectedRef, (snap) => {
            const isConnected = snap.val() === true;
            updateConnectionStatus(isConnected, isConnected ? "Connected to Firebase" : "Reconnecting...");
        });

    } catch (error) {
        console.error("Firebase initialization failed:", error);
        updateConnectionStatus(false, "Firebase config error. Check console.");
    }
}

/**
 * Attaches real-time listeners to the specified Firebase database paths.
 * When data changes, it calls updateState to refresh the application's state.
 */
export function attachFirebaseListeners() {
    if (!db) return;
    const paths = ['gate', 'parking', 'statistics', 'system', 'logs/entryLogs', 'logs/exitLogs', 'logs/voiceCommands'];
    paths.forEach(path => {
        onValue(ref(db, `SmartPark/${path}`), (snapshot) => {
            const key = path.split('/')[0]; // 'logs' for sub-paths
            const subKey = path.includes('/') ? path.split('/')[1] : null;
            updateState(key, snapshot.val(), subKey);
        });
    });
}

initFirebase();