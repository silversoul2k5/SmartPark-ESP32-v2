/**
 * @file utils.js
 * @description Utility functions and constants for the dashboard.
 */

// Dependency-free inline SVGs for UI icons.
export const ICONS = {
    mic: '<svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="9" y="2" width="6" height="12" rx="3"></rect><path d="M5 11a7 7 0 0 0 14 0"></path><line x1="12" y1="18" x2="12" y2="22"></line></svg>',
    mapPin: '<svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="10" r="7"></circle><circle cx="12" cy="10" r="2.4"></circle></svg>',
    radio: '<svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="2"></circle><circle cx="12" cy="12" r="8" stroke-dasharray="3 3"></circle></svg>',
    logIn: '<svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M9 3v18"></path><path d="M15 8l5 4-5 4"></path><path d="M20 12H9"></path></svg>',
    car: '<svg xmlns="http://www.w3.org/2000/svg" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M19 17h2c.6 0 1-.4 1-1v-3c0-2.2-1.8-4-4-4H6c-2.2 0-4 1.8-4 4v3c0 .6.4 1 1 1h2"/><path d="M19 17H5c-.6 0-1 .4-1 1v2c0 .6.4 1 1 1h14c.6 0 1-.4 1-1v-2c0-.6-.4-1-1-1Z"/><path d="M6.5 17.5h.01"/><path d="M17.5 17.5h.01"/></svg>',
    pieChart: '<svg xmlns="http://www.w3.org/2000/svg" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21.21 15.89A10 10 0 1 1 8 2.83"/><path d="M22 12A10 10 0 0 0 12 2v10z"/></svg>'
};

/**
 * Formats a timestamp into a relative time string (e.g., "5m ago").
 * @param {number} ts - The timestamp in milliseconds.
 * @param {number} tick - The current time in milliseconds.
 * @returns {string} The formatted relative time.
 */
export function formatRelative(ts, tick) {
    if (!ts) return 'never';
    const diff = Math.max(0, tick - ts);
    const s = Math.floor(diff / 1000);
    if (s < 5) return "just now";
    if (s < 60) return `${s}s ago`;
    const m = Math.floor(s / 60);
    if (m < 60) return `${m}m ago`;
    const h = Math.floor(m / 60);
    if (h < 24) return `${h}h ago`;
    return `${Math.floor(h / 24)}d ago`;
}

/**
 * Formats a timestamp into a clock time string (HH:MM:SS).
 * @param {number} ts - The timestamp in milliseconds.
 * @returns {string} The formatted clock time.
 */
export function formatClock(ts) {
    const d = new Date(ts);
    const p = (n) => String(n).padStart(2, "0");
    return `${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`;
}