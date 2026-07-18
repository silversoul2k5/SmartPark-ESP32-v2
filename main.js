/**
 * @file main.js
 * @description The main entry point for the SmartPark dashboard application.
 * It initializes the system and kicks off the necessary processes.
 */

import { attachFirebaseListeners } from './firebase.js';
import { appState } from './state.js';
import { renderAll } from './ui.js';

/**
 * Boots the application.
 */
function boot() {
    console.log("SmartPark Dashboard Initializing...");
    // Initial render with default state to show the UI shell immediately
    renderAll(appState);
    // Connect to Firebase and start listening for real-time data
    attachFirebaseListeners();
}

document.addEventListener("DOMContentLoaded", boot);