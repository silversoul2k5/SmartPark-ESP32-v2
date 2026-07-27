package de.kai_morich.simple_bluetooth_terminal;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import java.util.List;

/**
 * Draws the physical lot: 4 bays on a top row, 5 bays on a bottom row,
 * joined by a driving lane on the left — matching the layout photo.
 * Only two bays are wired to a real ultrasonic sensor (see LIVE_INDICES);
 * every other bay is drawn for spatial accuracy but always shown as
 * "not monitored" rather than guessed at, since there's no sensor there.
 */
public class ParkingMapView extends View {

    private static final int TOP_ROW_COUNT = 4;
    private static final int BOTTOM_ROW_COUNT = 5;
    private static final int SLOT_COUNT = TOP_ROW_COUNT + BOTTOM_ROW_COUNT;
    // Flat index 2 = top row, 3rd bay. Flat index 5 = bottom row, 2nd bay.
    // Keep in sync with esp32_parking_ai.ino's sensor wiring order and
    // smartpark-web's SENSOR_FLAT_INDICES.
    private static final int[] LIVE_INDICES = {2, 5};
    private static final long FRAME_DELAY_MS = 33L;

    private final Paint backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint laneFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hatchLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint laneDividerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint slotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint slotStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint notMonitoredStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint assignedStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pulseRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint statusPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint distancePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sensorGlyphPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ParkingState.SlotState[] slotStates = new ParkingState.SlotState[SLOT_COUNT];
    private final Integer[] slotDistancesCm = new Integer[SLOT_COUNT];

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable animator = new Runnable() {
        @Override
        public void run() {
            animatePulse();
            invalidate();
            handler.postDelayed(this, FRAME_DELAY_MS);
        }
    };

    private boolean expanded;
    private boolean animating;
    private float pulsePhase;
    private int preferredSlot = LIVE_INDICES[0] + 1;
    private int assignedSlot = LIVE_INDICES[0] + 1;

    public ParkingMapView(Context context) {
        super(context);
        init();
    }

    public ParkingMapView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public ParkingMapView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    void setExpanded(boolean expanded) {
        this.expanded = expanded;
        invalidate();
    }

    /**
     * states/distancesCm are positional in wire-order (index 0 = sensor 0,
     * index 1 = sensor 1) — NOT indexed by bay position. This method maps
     * them onto the two live bays (LIVE_INDICES); every other bay always
     * stays UNKNOWN, since there is no sensor reporting for it.
     */
    void setSlotStates(List<ParkingState.SlotState> states, List<Integer> distancesCm) {
        for (int i = 0; i < SLOT_COUNT; i++) {
            slotStates[i] = ParkingState.SlotState.UNKNOWN;
            slotDistancesCm[i] = null;
        }
        for (int wireIndex = 0; wireIndex < LIVE_INDICES.length; wireIndex++) {
            int bayIndex = LIVE_INDICES[wireIndex];
            if (states != null && wireIndex < states.size()) {
                slotStates[bayIndex] = states.get(wireIndex);
            }
            if (distancesCm != null && wireIndex < distancesCm.size()) {
                slotDistancesCm[bayIndex] = distancesCm.get(wireIndex);
            }
        }
        updateAssignedSlot();
        invalidate();
    }

    /** Only the two sensor-equipped bays are valid routing targets — we
     *  have no real data for the other seven, so we don't guide toward them. */
    void setPreferredSlot(int slot) {
        if (!isLiveIndex(slot - 1)) {
            return;
        }
        this.preferredSlot = slot;
        updateAssignedSlot();
        pulsePhase = 0f;
        invalidate();
    }

    private void updateAssignedSlot() {
        int primary = (preferredSlot - 1 == LIVE_INDICES[1]) ? LIVE_INDICES[1] : LIVE_INDICES[0];
        int secondary = (primary == LIVE_INDICES[0]) ? LIVE_INDICES[1] : LIVE_INDICES[0];
        if (isConsideredAvailable(primary)) {
            assignedSlot = primary + 1;
        } else if (isConsideredAvailable(secondary)) {
            assignedSlot = secondary + 1;
        } else {
            assignedSlot = primary + 1; // both occupied — keep pointing at the preferred one
        }
    }

    private boolean isConsideredAvailable(int bayIndex) {
        ParkingState.SlotState state = slotStates[bayIndex];
        return state == ParkingState.SlotState.FREE || state == ParkingState.SlotState.UNKNOWN;
    }

    private static boolean isLiveIndex(int bayIndex) {
        for (int liveIndex : LIVE_INDICES) {
            if (liveIndex == bayIndex) {
                return true;
            }
        }
        return false;
    }

    private void init() {
        for (int i = 0; i < SLOT_COUNT; i++) {
            slotStates[i] = ParkingState.SlotState.UNKNOWN;
        }

        setLayerType(View.LAYER_TYPE_SOFTWARE, null);

        backgroundPaint.setColor(Color.rgb(18, 20, 24));

        laneFillPaint.setColor(Color.rgb(28, 30, 35));

        hatchLinePaint.setColor(ContextCompat.getColor(getContext(), R.color.colorAccent));
        hatchLinePaint.setStyle(Paint.Style.STROKE);
        hatchLinePaint.setStrokeWidth(dp(3));
        hatchLinePaint.setAlpha(130);

        laneDividerPaint.setColor(ContextCompat.getColor(getContext(), R.color.colorAccent));
        laneDividerPaint.setStyle(Paint.Style.STROKE);
        laneDividerPaint.setStrokeWidth(dp(1.5f));
        laneDividerPaint.setAlpha(110);
        laneDividerPaint.setPathEffect(new DashPathEffect(new float[]{dp(8), dp(6)}, 0));

        slotPaint.setStyle(Paint.Style.FILL);

        slotStrokePaint.setColor(ContextCompat.getColor(getContext(), R.color.cardStroke));
        slotStrokePaint.setStyle(Paint.Style.STROKE);
        slotStrokePaint.setStrokeWidth(dp(1.5f));

        notMonitoredStrokePaint.setColor(ContextCompat.getColor(getContext(), R.color.cardStroke));
        notMonitoredStrokePaint.setStyle(Paint.Style.STROKE);
        notMonitoredStrokePaint.setStrokeWidth(dp(1.5f));
        notMonitoredStrokePaint.setPathEffect(new DashPathEffect(new float[]{dp(5), dp(4)}, 0));

        assignedStrokePaint.setColor(ContextCompat.getColor(getContext(), R.color.colorAccent));
        assignedStrokePaint.setStyle(Paint.Style.STROKE);
        assignedStrokePaint.setStrokeWidth(dp(3));

        pulseRingPaint.setStyle(Paint.Style.STROKE);
        pulseRingPaint.setStrokeWidth(dp(2.5f));

        titlePaint.setColor(ContextCompat.getColor(getContext(), R.color.textPrimary));
        titlePaint.setFakeBoldText(true);

        statusPaint.setFakeBoldText(true);

        distancePaint.setColor(ContextCompat.getColor(getContext(), R.color.textSecondary));
        distancePaint.setTypeface(android.graphics.Typeface.MONOSPACE);

        labelPaint.setColor(ContextCompat.getColor(getContext(), R.color.textSecondary));
        labelPaint.setFakeBoldText(true);
        labelPaint.setAlpha(160);
        labelPaint.setTextAlign(Paint.Align.CENTER);

        sensorGlyphPaint.setColor(ContextCompat.getColor(getContext(), R.color.textSecondary));
        sensorGlyphPaint.setStyle(Paint.Style.STROKE);
        sensorGlyphPaint.setStrokeWidth(dp(1.5f));
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startAnimationLoop();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopAnimationLoop();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        float width = getWidth();
        float height = getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }

        drawMapBase(canvas, width, height);
        drawSlots(canvas, width, height);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!expanded || event.getAction() != MotionEvent.ACTION_DOWN) {
            return false;
        }

        RectF[] slots = getSlotRects(getWidth(), getHeight());
        for (int i = 0; i < slots.length; i++) {
            if (slots[i].contains(event.getX(), event.getY())) {
                setPreferredSlot(i + 1);
                return true;
            }
        }
        return true;
    }

    private void drawMapBase(Canvas canvas, float width, float height) {
        RectF bounds = new RectF(0, 0, width, height);
        canvas.drawRoundRect(bounds, dp(16), dp(16), backgroundPaint);

        float laneTop = height * 0.44f;
        float laneBottom = height * 0.56f;
        RectF lane = new RectF(width * 0.02f, laneTop, width * 0.98f, laneBottom);
        canvas.drawRect(lane, laneFillPaint);
        canvas.drawLine(width * 0.05f, (laneTop + laneBottom) / 2f, width * 0.95f, (laneTop + laneBottom) / 2f, laneDividerPaint);

        RectF topHatch = new RectF(width * 0.02f, height * 0.06f, width * 0.30f, height * 0.42f);
        RectF bottomHatch = new RectF(width * 0.02f, height * 0.58f, width * 0.16f, height * 0.94f);
        drawHatch(canvas, topHatch);
        drawHatch(canvas, bottomHatch);

        labelPaint.setTextSize(sp(expanded ? 10 : 8));
        canvas.save();
        canvas.rotate(-90, topHatch.centerX(), topHatch.centerY());
        canvas.drawText("ENTRY", topHatch.centerX(), topHatch.centerY(), labelPaint);
        canvas.restore();
    }

    private void drawHatch(Canvas canvas, RectF area) {
        canvas.save();
        canvas.clipRect(area);
        float step = dp(10);
        float span = area.width() + area.height();
        for (float offset = -area.height(); offset < span; offset += step) {
            float x1 = area.left + offset;
            float y1 = area.bottom;
            float x2 = area.left + offset + area.height();
            float y2 = area.top;
            canvas.drawLine(x1, y1, x2, y2, hatchLinePaint);
        }
        canvas.restore();
    }

    private void drawSlots(Canvas canvas, float width, float height) {
        RectF[] slots = getSlotRects(width, height);
        for (int i = 0; i < slots.length; i++) {
            RectF rect = slots[i];
            boolean live = isLiveIndex(i);
            ParkingState.SlotState state = slotStates[i];

            slotPaint.setColor(getSlotColor(state));
            canvas.drawRoundRect(rect, dp(10), dp(10), slotPaint);

            boolean isAssigned = live && (i + 1 == assignedSlot);
            if (isAssigned) {
                canvas.drawRoundRect(rect, dp(10), dp(10), assignedStrokePaint);
                drawPulseRing(canvas, rect, getSlotColor(state));
            } else {
                canvas.drawRoundRect(rect, dp(10), dp(10), live ? slotStrokePaint : notMonitoredStrokePaint);
            }

            float maxTextWidth = rect.width() - dp(14);

            titlePaint.setColor(live ? ContextCompat.getColor(getContext(), R.color.textPrimary) : Color.argb(120, 246, 244, 236));
            drawFittedText(canvas, "P", rect.left + dp(8), rect.top + dp(expanded ? 24 : 20), maxTextWidth, titlePaint, sp(expanded ? 18 : 14), sp(11));

            if (live) {
                statusPaint.setColor(state == ParkingState.SlotState.OCCUPIED
                        ? Color.rgb(255, 138, 128)
                        : Color.rgb(129, 199, 132));
                String statusText = state.getLabel();
                drawFittedText(canvas, statusText, rect.left + dp(8), rect.bottom - dp(expanded ? 26 : 20), maxTextWidth, statusPaint, sp(expanded ? 13 : 10), sp(8));

                Integer distance = slotDistancesCm[i];
                if (distance != null && distance >= 0) {
                    String distText = distance + "cm";
                    drawFittedText(canvas, distText, rect.left + dp(8), rect.bottom - dp(8), maxTextWidth, distancePaint, sp(expanded ? 11 : 9), sp(7));
                }

                drawSensorGlyph(canvas, rect.centerX(), rect.top + rect.height() * 0.56f);
            }
        }
    }

    private void drawSensorGlyph(Canvas canvas, float cx, float cy) {
        float w = dp(22);
        float h = dp(13);
        RectF body = new RectF(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
        canvas.drawRoundRect(body, dp(3), dp(3), sensorGlyphPaint);
        canvas.drawCircle(cx - w * 0.22f, cy, h * 0.32f, sensorGlyphPaint);
        canvas.drawCircle(cx + w * 0.22f, cy, h * 0.32f, sensorGlyphPaint);
    }

    private void drawPulseRing(Canvas canvas, RectF rect, int color) {
        float scale = 1f + pulsePhase * 0.14f;
        int alpha = (int) (150 * (1f - pulsePhase));
        float cx = rect.centerX();
        float cy = rect.centerY();
        float w = rect.width() * scale;
        float h = rect.height() * scale;
        RectF scaled = new RectF(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
        pulseRingPaint.setColor(color);
        pulseRingPaint.setAlpha(Math.max(0, Math.min(255, alpha)));
        canvas.drawRoundRect(scaled, dp(12), dp(12), pulseRingPaint);
    }

    /** Shrinks paint's text size until `text` fits within maxWidth (never below minSize), then draws it. */
    private void drawFittedText(Canvas canvas, String text, float x, float y, float maxWidth, Paint paint, float startSize, float minSize) {
        float size = startSize;
        paint.setTextSize(size);
        while (size > minSize && paint.measureText(text) > maxWidth) {
            size -= 1f;
            paint.setTextSize(size);
        }
        canvas.drawText(text, x, y, paint);
    }

    private RectF[] getSlotRects(float width, float height) {
        RectF[] rects = new RectF[SLOT_COUNT];

        float topLeft = width * 0.34f;
        float topRight = width * 0.98f;
        float topY = height * 0.06f;
        float topBottom = height * 0.42f;
        float topBayW = (topRight - topLeft) / TOP_ROW_COUNT;
        float topGap = topBayW * 0.08f;

        for (int col = 0; col < TOP_ROW_COUNT; col++) {
            float x = topLeft + col * topBayW;
            rects[col] = new RectF(x + topGap / 2, topY, x + topBayW - topGap / 2, topBottom);
        }

        float bottomLeft = width * 0.18f;
        float bottomRight = width * 0.98f;
        float bottomY = height * 0.58f;
        float bottomBottom = height * 0.94f;
        float bottomBayW = (bottomRight - bottomLeft) / BOTTOM_ROW_COUNT;
        float bottomGap = bottomBayW * 0.08f;

        for (int col = 0; col < BOTTOM_ROW_COUNT; col++) {
            float x = bottomLeft + col * bottomBayW;
            rects[TOP_ROW_COUNT + col] = new RectF(x + bottomGap / 2, bottomY, x + bottomBayW - bottomGap / 2, bottomBottom);
        }

        return rects;
    }

    private int getSlotColor(ParkingState.SlotState state) {
        switch (state) {
            case FREE:
                return ContextCompat.getColor(getContext(), R.color.slotFree);
            case OCCUPIED:
                return ContextCompat.getColor(getContext(), R.color.slotOccupied);
            default:
                return ContextCompat.getColor(getContext(), R.color.slotUnknown);
        }
    }

    private void animatePulse() {
        pulsePhase += 0.018f;
        if (pulsePhase >= 1f) {
            pulsePhase = 0f;
        }
    }

    private void startAnimationLoop() {
        if (!animating) {
            animating = true;
            handler.post(animator);
        }
    }

    private void stopAnimationLoop() {
        animating = false;
        handler.removeCallbacks(animator);
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    private float sp(float value) {
        return value * getResources().getDisplayMetrics().scaledDensity;
    }
}
