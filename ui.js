/**
 * @file ui.js
 * @description Contains all functions for rendering and updating the DOM.
 * All functions are pure, taking state as input and returning HTML strings or performing DOM mutations.
 */

import { ICONS, formatRelative, formatClock } from './utils.js';

let nowTick = Date.now();
setInterval(() => { nowTick = Date.now(); }, 1000);

/**
 * Main render loop, called whenever state changes.
 * @param {object} state - The global application state.
 */
export function renderAll(state) {
    renderHeader(state);
    renderMap(state);
    renderGatePanel(state);
    renderStats(state);
    renderLogs(state.logs.entryLogs, 'eventLogContainer', 'Entry');
    renderLogs(state.logs.voiceCommands, 'voiceLogContainer', 'Voice');
    // Future: renderCharts(state);
}

export function updateConnectionStatus(isConnected, message) {
    const statusEl = document.getElementById('connectionStatus');
    const indicatorEl = document.getElementById('systemStatusIndicator');
    if (statusEl) {
        statusEl.textContent = message;
        statusEl.style.color = isConnected ? 'var(--spk-free)' : 'var(--spk-signal)';
    }
    if (indicatorEl) {
        indicatorEl.style.color = isConnected ? 'var(--spk-free)' : 'var(--spk-signal)';
        indicatorEl.classList.toggle('spk-blink', !isConnected);
    }
}

function renderHeader(state) {
    const el = document.getElementById("headerBadges");
    if (!el) return;

    const { availableSlots = 0, occupiedSlots = 0 } = state.statistics;
    const totalSlots = availableSlots + occupiedSlots;
    const lastUpdate = state.system.lastUpdate ? formatRelative(state.system.lastUpdate, nowTick) : 'N/A';

    el.innerHTML = `
        <div class="spk-card" style="padding:6px 12px;">
            <span class="spk-mono" style="font-size:13px;color:var(--spk-free);">${availableSlots}</span>
            <span class="spk-mono" style="font-size:13px;color:var(--spk-ink-dim);"> / ${totalSlots} free</span>
        </div>
        <div class="spk-card spk-mono" style="padding:6px 12px;font-size:13px;color:var(--spk-ink-dim);">
            <span class="spk-label">UPDATED </span>
            ${lastUpdate}
        </div>
        <div class="spk-card spk-mono" style="padding:6px 12px;font-size:13px;color:var(--spk-ink-dim);">${formatClock(nowTick)}</div>
    `;
}

function renderMap(state) {
    const el = document.getElementById("mapContainer");
    if (!el) return;

    // --- Map Geometry (retained from original) ---
    const VIEW_W = 700, VIEW_H = 460, LANE_W = 140, COLS = 2; // Simplified to 4 slots total
    const COL_W = (VIEW_W - LANE_W) / COLS;
    const TOP_Y0 = 40, TOP_Y1 = 182;
    const BOT_Y0 = 278, BOT_Y1 = 420;
    const BUS_Y = (AISLE_Y0 + AISLE_Y1) / 2;
    const AISLE_Y0 = 190, AISLE_Y1 = 270;
    const HUB = { x: 70, y: BUS_Y };

    const slotIds = Object.keys(state.parking).sort();
    const slotGeometry = slotIds.map((id, idx) => {
        const i = idx % COLS;
        const row = idx < COLS ? "top" : "bottom";
        const x = LANE_W + COL_W * i + 9, w = COL_W - 18;
        const y = (row === "top" ? TOP_Y0 : BOT_Y0) + 8;
        const h = (row === "top" ? TOP_Y1 - TOP_Y0 : BOT_Y1 - BOT_Y0) - 16;
        const cx = LANE_W + COL_W * (i + 0.5);
        return { id, row, x, y, w, h, cx, cy: y + h / 2 };
    });

    const slotEls = slotGeometry.map(geom => {
        const slotData = state.parking[geom.id] || { occupied: false };
        const occ = slotData.occupied;
        const tip = `${geom.id} - ${occ ? "Occupied" : "Free"}`;
        return `
            <g class="spk-slot" data-slot-id="${geom.id}">
                <rect x="${geom.x}" y="${geom.y}" width="${geom.w}" height="${geom.h}" rx="7" 
                      fill="${occ ? "var(--spk-occupied-dim)" : "var(--spk-free-dim)"}" 
                      stroke="${occ ? "var(--spk-occupied)" : "var(--spk-free)"}" stroke-width="1.6"/>
                <text x="${geom.x + 8}" y="${geom.y + 17}" class="spk-mono" font-size="11" font-weight="700" fill="${occ ? "var(--spk-occupied)" : "var(--spk-free)"}">${geom.id.replace('slot', '')}</text>
                <text x="${geom.x + geom.w / 2}" y="${geom.cy + 5}" text-anchor="middle" class="spk-mono" font-size="9.5" fill="var(--spk-ink-dim)" style="text-transform:uppercase;letter-spacing:.05em;">${occ ? "occupied" : "free"}</text>
                <title>${tip}</title>
            </g>`;
    }).join("");

    const gateOpen = state.gate.status === 'open';

    el.innerHTML = `<svg viewBox="0 0 ${VIEW_W} ${VIEW_H}" style="width:100%;height:auto;display:block;">
        <defs><pattern id="spkDots" width="18" height="18" patternUnits="userSpaceOnUse"><circle cx="1.2" cy="1.2" r="1.2" fill="var(--spk-line)"/></pattern></defs>
        <rect x="0" y="0" width="${VIEW_W}" height="${VIEW_H}" fill="var(--spk-panel)"/>
        <rect x="${LANE_W}" y="0" width="${VIEW_W - LANE_W}" height="${VIEW_H}" fill="url(#spkDots)"/>
        <rect x="0" y="0" width="${LANE_W}" height="${VIEW_H}" fill="var(--spk-panel2)"/>
        <text x="${HUB.x}" y="${26}" text-anchor="middle" class="spk-mono" font-size="9" fill="var(--spk-ink-dim)" letter-spacing="1">EXIT</text>
        <text x="${HUB.x}" y="${VIEW_H - 6}" text-anchor="middle" class="spk-mono" font-size="9" fill="var(--spk-ink-dim)" letter-spacing="1">ENTRANCE</text>
        <g transform="translate(${HUB.x}, ${BUS_Y})">
            <rect x="-16" y="-11" width="32" height="22" rx="4" fill="var(--spk-panel2)" stroke="var(--spk-cyan)" stroke-width="1.3"/>
            <text text-anchor="middle" y="4" class="spk-mono" font-size="8" fill="var(--spk-cyan)">ESP32</text>
        </g>
        <g>
            <circle cx="22" cy="441" r="3.5" fill="${gateOpen ? "var(--spk-signal)" : "var(--spk-line-bright)"}"/>
            <rect class="spk-gate-bar" x="22" y="438.5" width="96" height="5" rx="2.5" fill="${gateOpen ? "var(--spk-signal)" : "var(--spk-ink-dim)"}" style="transform:${gateOpen ? "rotate(-70deg)" : "rotate(0deg)"};"/>
        </g>
        ${slotEls}
        ${slotGeometry.length === 0 ? `<text x="${VIEW_W/2}" y="${VIEW_H/2}" text-anchor="middle" class="spk-mono" font-size="12" fill="var(--spk-ink-dim)">Waiting for ESP32 to publish parking data...</text>` : ''}
    </svg>`;
}

function renderGatePanel(state) {
    const el = document.getElementById("gatePanelContainer");
    if (!el) return;
    const isOpen = state.gate.status === 'open';
    el.innerHTML = `
        <div class="flex items-center justify-between" style="margin-bottom:10px;">
            <span class="spk-label">gate status</span>
            <span class="spk-mono" style="font-size:11.5px;padding:3px 9px;border-radius:999px;background:${isOpen ? "var(--spk-signal-dim)" : "var(--spk-panel2)"};color:${isOpen ? "var(--spk-signal)" : "var(--spk-ink-dim)"};border:1px solid ${isOpen ? "var(--spk-signal)" : "var(--spk-line-bright)"};">
                ${state.gate.status.toUpperCase()}
            </span>
        </div>
        <div style="font-size:11px;color:var(--spk-ink-dim);margin-top:8px;">
            Gate status is updated in real-time from the ESP32.
        </div>
    `;
}

function statTile(label, value, icon) {
    return `<div class="spk-card" style="padding:12px 14px;">
        <div class="flex items-center justify-between">
            <span class="spk-label">${label}</span>
            <span style="color:var(--spk-ink-dim);display:flex;">${icon}</span>
        </div>
        <div class="spk-mono" style="font-size:22px;font-weight:700;margin-top:6px;color:var(--spk-ink);">${value}</div>
    </div>`;
}

function renderStats(state) {
    const statsEl = document.getElementById("statsContainer");
    if (!statsEl) return;

    const {
        carsToday = 0,
        occupiedSlots = 0,
        availableSlots = 0,
        occupancyPercentage = 0
    } = state.statistics;

    statsEl.innerHTML =
        statTile("Available", availableSlots, ICONS.mapPin) +
        statTile("Occupied", occupiedSlots, ICONS.car) +
        statTile("Cars Today", carsToday, ICONS.logIn) +
        statTile("Occupancy", `${occupancyPercentage}%`, ICONS.pieChart);
}

function renderLogs(logData, containerId, type) {
    const el = document.getElementById(containerId);
    if (!el) return;

    if (!logData || Object.keys(logData).length === 0) {
        el.innerHTML = `<div class="log-item" style="font-size:12px;color:var(--spk-ink-dim);padding:10px 2px;">No ${type.toLowerCase()} logs yet.</div>`;
        return;
    }

    const logEntries = Object.entries(logData)
        .sort((a, b) => b[1].timestamp - a[1].timestamp) // Sort by timestamp descending
        .slice(0, 10); // Get latest 10

    el.innerHTML = logEntries.map(([key, log]) => {
        let text = '';
        let icon = ICONS.radio;
        if (type === 'Entry') {
            text = `Vehicle entered Slot ${log.slotId}`;
            icon = ICONS.logIn;
        } else if (type === 'Voice') {
            text = `"${log.command}"`;
            icon = ICONS.mic;
        }
        // Add more log types (exit, gate) as needed

        return `
            <div class="flex items-center justify-between log-item">
                <div class="flex items-center gap-8" style="min-width:0;">
                    <span style="color:var(--spk-cyan);display:flex;">${icon}</span>
                    <span class="log-text">${text}</span>
                </div>
                <span class="spk-mono log-time">${formatRelative(log.timestamp, nowTick)}</span>
            </div>
        `;
    }).join("");
}