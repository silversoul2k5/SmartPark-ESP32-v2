/**
 * @file state.js
 * @description Manages the application's central state.
 * It holds the live data from Firebase and triggers UI updates when the state changes.
 */

import { renderAll } from './ui.js';

// The single source of truth for the application's data.
export const appState = {
    gate: { status: 'unknown', updated: 0 },
    parking: {}, // e.g., { slot1: { occupied: false, ... }, slot2: ... }
    statistics: {
        carsToday: 0,
        occupiedSlots: 0,
        availableSlots: 0,
        occupancyPercentage: 0
    },
    system: {
        online: false,
        lastUpdate: 0
    },
    logs: {
        entryLogs: {},
        exitLogs: {},
        voiceCommands: {}
    },
    ui: {
        lastFlashedSlot: null
    }
};

let lastParkingState = {};

/**
 * Updates a part of the application state and triggers a re-render.
 * @param {string} key - The top-level key in appState to update (e.g., 'gate', 'parking').
 * @param {*} value - The new value for the key.
 * @param {string|null} subKey - An optional sub-key, used for nested objects like 'logs'.
 */
export function updateState(key, value, subKey = null) {
    if (value === null || typeof value === 'undefined') return;

    if (key === 'logs' && subKey) {
        appState.logs[subKey] = value;
    } else {
        appState[key] = value;
    }

    // Detect which slot just changed to add a visual flash effect
    if (key === 'parking') {
        // This logic can be enhanced to find the exact changed slot
        lastParkingState = value;
    }

    // Re-render all components with the new state.
    renderAll(appState);
}