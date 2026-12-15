package com.arismggr.periodtracking.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.arismggr.periodtracking.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Lies over the whole home page and lets the user feed the character: foods in a tray beside it
 * can be dragged onto its head. Draws the character's mouth (it opens as food comes near and
 * chomps after eating), the food being dragged, and hearts that float up after a meal.
 * It never takes touches itself; the tray's foods do.
 */
public class FeedingOverlay extends View {
    /** Told when the character has eaten something. */
    interface Listener {
        void onFed();
    }

    private static final String[] FOODS = {"🐟", "🥛", "🍗", "🧁"};
    private static final int[] FOOD_NAMES = {R.string.food_fish, R.string.food_milk, R.string.food_chicken, R.string.food_cupcake};
    private static final float FOOD_SP = 30;
    private static final long REFILL_DELAY = 1000;

    private ImageView character;
    private Appearance.Character info;
    private Listener listener;

    private final Paint foodPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mouthPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tonguePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint heartPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mouthClip = new Path();
    private final RectF oval = new RectF();
    private final int[] here = new int[2];
    private final int[] there = new int[2];
    private final float density;
    private final int touchSlop;

    /** 0 = closed (not drawn), 1 = wide open. */
    private float mouthOpen;

    /** The food being dragged or flying, or null; with its centre and size. */
    @Nullable private String food;
    @Nullable private View foodSlot;
    private float foodX, foodY, foodScale = 1;
    private float grabDx, grabDy, downX, downY;
    private boolean moved;

    private final List<float[]> hearts = new ArrayList<>(); // x, y, sideways drift, start delay
    private float heartsProgress = 1;

    @Nullable private ValueAnimator flight;
    @Nullable private ValueAnimator chomps;
    @Nullable private ValueAnimator heartsAnim;

    public FeedingOverlay(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        foodPaint.setTextAlign(Paint.Align.CENTER);
        foodPaint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, FOOD_SP, getResources().getDisplayMetrics()));
        mouthPaint.setColor(0xFF7A1426);
        tonguePaint.setColor(0xFFE8788A);
        heartPaint.setTextAlign(Paint.Align.CENTER);
        heartPaint.setTextSize(22 * density);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** Connects the overlay to the character's picture and fills the tray (once) with foods. */
    void setup(ImageView character, LinearLayout tray, Appearance.Character info, int heartColor, Listener listener) {
        this.character = character;
        this.info = info;
        this.listener = listener;
        heartPaint.setColor(heartColor);
        if (tray.getChildCount() > 0) return;
        for (int i = 0; i < FOODS.length; i++) {
            TextView item = new TextView(getContext());
            item.setText(FOODS[i]);
            item.setTextSize(TypedValue.COMPLEX_UNIT_SP, FOOD_SP);
            item.setGravity(Gravity.CENTER);
            int pad = Math.round(6 * density);
            item.setPadding(pad, pad, pad, pad);
            item.setContentDescription(getContext().getString(R.string.feed_with, getContext().getString(FOOD_NAMES[i])));
            String emoji = FOODS[i];
            // A tap (or TalkBack's double tap) sends the food flying into the mouth.
            item.setOnClickListener(v -> {
                if (food == null) pickUp(v, emoji);
                if (foodSlot == v) eat();
            });
            item.setOnTouchListener((v, e) -> onFoodTouch(v, e, emoji));
            tray.addView(item, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }
    }

    // ----- Dragging -----

    private boolean onFoodTouch(View v, MotionEvent e, String emoji) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (food != null) return false; // another food is still in the air
                v.getParent().requestDisallowInterceptTouchEvent(true); // keep the page from scrolling
                pickUp(v, emoji);
                getLocationOnScreen(here);
                grabDx = e.getRawX() - here[0] - foodX;
                grabDy = e.getRawY() - here[1] - foodY;
                downX = e.getRawX();
                downY = e.getRawY();
                moved = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (foodSlot != v) return false;
                if (Math.hypot(e.getRawX() - downX, e.getRawY() - downY) > touchSlop) moved = true;
                getLocationOnScreen(here);
                foodX = e.getRawX() - here[0] - grabDx;
                foodY = e.getRawY() - here[1] - grabDy;
                mouthOpen = nearness();
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                if (foodSlot != v) return false;
                if (!moved) v.performClick();
                else if (onHead(foodX, foodY)) eat();
                else putBack();
                return true;
            case MotionEvent.ACTION_CANCEL:
                if (foodSlot == v) putBack();
                return true;
            default:
                return true;
        }
    }

    /** Lifts a food out of its tray slot: the slot empties and the overlay draws the food instead. */
    private void pickUp(View slot, String emoji) {
        if (chomps != null) chomps.cancel();
        slot.animate().cancel(); // it may still be popping back in after the last meal
        slot.setScaleX(1f);
        slot.setScaleY(1f);
        food = emoji;
        foodSlot = slot;
        foodScale = 1;
        float[] c = centre(slot);
        foodX = c[0];
        foodY = c[1];
        slot.setAlpha(0f);
        invalidate();
    }

    /** The food flies into the mouth, the mouth chomps, hearts float up and the slot refills. */
    private void eat() {
        View slot = foodSlot;
        float[] mouth = mouth();
        float fromX = foodX, fromY = foodY;
        if (listener != null) listener.onFed();
        flight = ValueAnimator.ofFloat(0f, 1f);
        flight.setDuration(170);
        flight.setInterpolator(new AccelerateInterpolator());
        flight.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            foodX = fromX + (mouth[0] - fromX) * t;
            foodY = fromY + (mouth[1] - fromY) * t;
            foodScale = 1f - 0.8f * t;
            mouthOpen = Math.max(mouthOpen, t);
            invalidate();
        });
        flight.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                food = null;
                foodSlot = null;
                chomp();
                floatHearts(mouth);
                if (slot != null) refill(slot);
            }
        });
        flight.start();
    }

    /** A missed drop: the food glides back to its slot. */
    private void putBack() {
        View slot = foodSlot;
        if (slot == null) return;
        float[] home = centre(slot);
        float fromX = foodX, fromY = foodY, fromOpen = mouthOpen;
        flight = ValueAnimator.ofFloat(0f, 1f);
        flight.setDuration(220);
        flight.setInterpolator(new DecelerateInterpolator());
        flight.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            foodX = fromX + (home[0] - fromX) * t;
            foodY = fromY + (home[1] - fromY) * t;
            mouthOpen = fromOpen * (1 - t);
            invalidate();
        });
        flight.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                slot.setAlpha(1f);
                food = null;
                foodSlot = null;
                mouthOpen = 0;
                invalidate();
            }
        });
        flight.start();
    }

    private void refill(View slot) {
        slot.setScaleX(0f);
        slot.setScaleY(0f);
        slot.setAlpha(1f);
        slot.animate().scaleX(1f).scaleY(1f).setStartDelay(REFILL_DELAY).setDuration(260)
                .setInterpolator(new OvershootInterpolator(2.5f)).start();
    }

    // ----- Mouth and hearts -----

    /** Two and a half chomps, starting wide open and ending closed. */
    private void chomp() {
        chomps = ValueAnimator.ofFloat(0f, 2.5f);
        chomps.setDuration(750);
        chomps.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            mouthOpen = (float) (0.5 + 0.5 * Math.cos(2 * Math.PI * t));
            invalidate();
        });
        chomps.start();
    }

    private void floatHearts(float[] from) {
        if (heartsAnim != null) heartsAnim.cancel();
        hearts.clear();
        float spread = 18 * density;
        hearts.add(new float[] {from[0] - spread, from[1], -0.6f, 0f});
        hearts.add(new float[] {from[0] + spread, from[1], 0.6f, 0.15f});
        hearts.add(new float[] {from[0], from[1] - spread, 0f, 0.3f});
        heartsAnim = ValueAnimator.ofFloat(0f, 1f);
        heartsAnim.setDuration(1300);
        heartsAnim.addUpdateListener(a -> {
            heartsProgress = (float) a.getAnimatedValue();
            invalidate();
        });
        heartsAnim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                hearts.clear();
                invalidate();
            }
        });
        heartsAnim.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (character == null || character.getVisibility() != VISIBLE) return;
        if (mouthOpen > 0.03f) drawMouth(canvas);
        for (float[] h : hearts) {
            float p = (heartsProgress - h[3]) / (1 - h[3]);
            if (p <= 0) continue;
            float rise = 110 * density * p;
            float x = h[0] + h[2] * 40 * density * p + (float) Math.sin(p * Math.PI * 3) * 6 * density;
            heartPaint.setAlpha(Math.round(255 * (1 - p * p)));
            canvas.drawText("♥︎", x, h[1] - rise, heartPaint);
        }
        if (food != null) {
            canvas.save();
            canvas.scale(foodScale, foodScale, foodX, foodY);
            Paint.FontMetrics fm = foodPaint.getFontMetrics();
            canvas.drawText(food, foodX, foodY - (fm.ascent + fm.descent) / 2, foodPaint);
            canvas.restore();
        }
    }

    /** A dark red oval with a pink tongue, hanging from just under the nose. */
    private void drawMouth(Canvas canvas) {
        float[] m = mouth();
        float size = pictureWidth();
        float w = size * (0.07f + 0.04f * mouthOpen);
        float h = size * 0.10f * mouthOpen;
        oval.set(m[0] - w / 2, m[1] - h * 0.25f, m[0] + w / 2, m[1] + h * 0.75f);
        canvas.drawOval(oval, mouthPaint);
        canvas.save();
        mouthClip.reset();
        mouthClip.addOval(oval, Path.Direction.CW);
        canvas.clipPath(mouthClip);
        RectF tongue = new RectF(oval.left + w * 0.15f, oval.bottom - h * 0.45f, oval.right - w * 0.15f, oval.bottom + h * 0.3f);
        canvas.drawOval(tongue, tonguePaint);
        canvas.restore();
    }

    // ----- Geometry (all in this view's coordinates) -----

    /** How far open the mouth is while food is dragged: 1 when close, 0 when far away. */
    private float nearness() {
        float[] m = mouth();
        double d = Math.hypot(foodX - m[0], foodY - m[1]);
        float near = 30 * density, far = pictureWidth() * 0.9f;
        return (float) Math.max(0, Math.min(1, (far - d) / (far - near)));
    }

    private boolean onHead(float x, float y) {
        float[] a = onPicture(info.head[0], info.head[1]);
        float[] b = onPicture(info.head[2], info.head[3]);
        return x >= a[0] && x <= b[0] && y >= a[1] && y <= b[1];
    }

    private float[] mouth() {
        return onPicture(info.mouthX, info.mouthY);
    }

    private float pictureWidth() {
        return onPicture(1, 0)[0] - onPicture(0, 0)[0];
    }

    /** A point given as fractions of the character picture, where it is drawn on screen. */
    private float[] onPicture(float fx, float fy) {
        Drawable d = character.getDrawable();
        float[] p = {fx * (d == null ? 0 : d.getIntrinsicWidth()), fy * (d == null ? 0 : d.getIntrinsicHeight())};
        character.getImageMatrix().mapPoints(p);
        character.getLocationOnScreen(there);
        getLocationOnScreen(here);
        p[0] += there[0] - here[0] + character.getPaddingLeft();
        p[1] += there[1] - here[1] + character.getPaddingTop();
        return p;
    }

    private float[] centre(View v) {
        v.getLocationOnScreen(there);
        getLocationOnScreen(here);
        return new float[] {there[0] - here[0] + v.getWidth() / 2f, there[1] - here[1] + v.getHeight() / 2f};
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (flight != null) flight.cancel();
        if (chomps != null) chomps.cancel();
        if (heartsAnim != null) heartsAnim.cancel();
    }
}
