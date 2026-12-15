package com.arismggr.periodtracking.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PetTest {
    private static final long H = Pet.HOUR;
    private static final float EPS = 1e-4f;

    /** A pet with both bars full at time {@code t}. */
    private static Pet fullAt(long t) {
        Pet pet = Pet.fresh(t - Pet.ENERGY_FULL_AFTER);
        pet.setAsleep(true, t - Pet.ENERGY_FULL_AFTER);
        pet.setAsleep(false, t);
        for (int i = 0; i < 10; i++) pet.feed(t);
        return pet;
    }

    @Test
    public void aNewPetStartsAtAQuarter() {
        Pet pet = Pet.fresh(0);
        assertEquals(0.25f, pet.food(0), EPS);
        assertEquals(0.25f, pet.energy(0), EPS);
        assertFalse(pet.asleep());
        assertFalse(pet.hungry(0));
        assertFalse(pet.sleepy(0));
    }

    @Test
    public void foodEmptiesInSixHours() {
        Pet pet = fullAt(0);
        assertEquals(1f, pet.food(0), EPS);
        assertEquals(0.5f, pet.food(3 * H), EPS);
        assertEquals(0f, pet.food(6 * H), EPS);
        assertEquals(0f, pet.food(100 * H), EPS);
        assertFalse(pet.hungry(4 * H));
        assertTrue(pet.hungry(5 * H));
    }

    @Test
    public void eachFoodAddsTenPercentUpToFull() {
        Pet pet = Pet.fresh(0);
        pet.feed(0);
        assertEquals(0.35f, pet.food(0), EPS);
        for (int i = 0; i < 20; i++) pet.feed(0);
        assertEquals(1f, pet.food(0), EPS);
    }

    @Test
    public void energyDrainsAwakeAndRefillsAsleep() {
        Pet pet = fullAt(0);
        assertEquals(0.5f, pet.energy(8 * H), EPS);
        assertTrue(pet.sleepy(14 * H));
        pet.setAsleep(true, 16 * H); // empty
        assertFalse(pet.sleepy(16 * H)); // asleep, so not "sleepy"
        assertEquals(0.5f, pet.energy(20 * H), EPS);
        assertEquals(1f, pet.energy(30 * H), EPS);
        pet.setAsleep(false, 30 * H);
        assertEquals(1f, pet.energy(30 * H), EPS);
        assertEquals(0.5f, pet.energy(38 * H), EPS);
    }

    @Test
    public void hungerKeepsDrainingAndNoEatingWhileAsleep() {
        Pet pet = fullAt(0);
        pet.setAsleep(true, 0);
        pet.feed(3 * H);
        assertEquals(0.5f, pet.food(3 * H), EPS);
    }

    @Test
    public void aClockSetBackwardsRefillsNothing() {
        Pet pet = Pet.fresh(10 * H);
        assertEquals(0.25f, pet.food(0), EPS);
        assertEquals(0.25f, pet.energy(0), EPS);
    }

    @Test
    public void savedStateRoundTrips() throws Exception {
        Pet pet = Pet.fresh(0);
        pet.setAsleep(true, 2 * H);
        Pet back = Pet.fromJson(pet.toJson(), 99);
        assertTrue(back.asleep());
        assertEquals(pet.food(5 * H), back.food(5 * H), EPS);
        assertEquals(pet.energy(5 * H), back.energy(5 * H), EPS);
    }
}
