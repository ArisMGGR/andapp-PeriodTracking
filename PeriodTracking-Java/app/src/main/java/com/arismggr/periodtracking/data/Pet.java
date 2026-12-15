package com.arismggr.periodtracking.data;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * The home-page character's needs: a food bar that empties over time and an energy bar that
 * empties while it is awake and fills back up while it sleeps. Levels are 0..1 and are stored
 * as a value at a moment in time, so they keep changing while the app is closed.
 */
public final class Pet {
    public static final long HOUR = 60 * 60 * 1000L;
    /** Full to empty when never fed. */
    public static final long FOOD_EMPTY_AFTER = 6 * HOUR;
    /** How much one food fills the food bar. */
    public static final float FOOD_PER_MEAL = 0.10f;
    /** Full to empty while awake. */
    public static final long ENERGY_EMPTY_AFTER = 16 * HOUR;
    /** Empty to full while asleep. */
    public static final long ENERGY_FULL_AFTER = 8 * HOUR;
    /** Below this the character says it is hungry or sleepy. */
    public static final float LOW = 0.20f;

    private float food;
    private long foodAt;
    private float energy;
    private long energyAt;
    private boolean asleep;

    private Pet(float food, long foodAt, float energy, long energyAt, boolean asleep) {
        this.food = clamp(food);
        this.foodAt = foodAt;
        this.energy = clamp(energy);
        this.energyAt = energyAt;
        this.asleep = asleep;
    }

    /** Food and energy a new pet starts with: low, so it wants looking after straight away. */
    public static final float START_LEVEL = 0.25f;

    /** A new pet: awake, a bit hungry and tired. */
    public static Pet fresh(long now) {
        return new Pet(START_LEVEL, now, START_LEVEL, now, false);
    }

    public float food(long now) {
        return clamp(food - elapsed(foodAt, now) / (float) FOOD_EMPTY_AFTER);
    }

    public float energy(long now) {
        float dt = elapsed(energyAt, now);
        return clamp(asleep ? energy + dt / ENERGY_FULL_AFTER : energy - dt / ENERGY_EMPTY_AFTER);
    }

    public boolean asleep() {
        return asleep;
    }

    public boolean hungry(long now) {
        return food(now) < LOW;
    }

    public boolean sleepy(long now) {
        return !asleep && energy(now) < LOW;
    }

    /** One food eaten; does nothing while asleep. */
    public void feed(long now) {
        if (asleep) return;
        food = clamp(food(now) + FOOD_PER_MEAL);
        foodAt = now;
    }

    public void setAsleep(boolean sleep, long now) {
        if (sleep == asleep) return;
        energy = energy(now);
        energyAt = now;
        asleep = sleep;
    }

    // ----- Storage -----

    public JSONObject toJson() throws JSONException {
        return new JSONObject()
                .put("food", food).put("foodAt", foodAt)
                .put("energy", energy).put("energyAt", energyAt)
                .put("asleep", asleep);
    }

    /** Reads saved state; anything missing or broken starts fresh. */
    public static Pet fromJson(JSONObject o, long now) {
        if (o == null) return fresh(now);
        return new Pet((float) o.optDouble("food", START_LEVEL), o.optLong("foodAt", now),
                (float) o.optDouble("energy", START_LEVEL), o.optLong("energyAt", now), o.optBoolean("asleep", false));
    }

    private static float elapsed(long from, long now) {
        return Math.max(0, now - from); // a clock set backwards does not refill anything
    }

    private static float clamp(float v) {
        if (Float.isNaN(v)) return START_LEVEL;
        return Math.max(0, Math.min(1, v));
    }
}
