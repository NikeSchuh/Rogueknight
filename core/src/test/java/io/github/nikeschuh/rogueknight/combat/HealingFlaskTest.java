package io.github.nikeschuh.rogueknight.combat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class HealingFlaskTest {
    @Test
    void fullHealthDoesNotSpendAndHealingClampsToWhatIsMissing() {
        var flask = HealingFlask.starter();
        var health = new ResourcePool(100);
        assertEquals(new HealingFlask.Drink(HealingFlask.Status.FULL_HEALTH, 0), flask.drink(health));
        assertEquals(3, flask.charges());
        health.drain(8);
        assertEquals(new HealingFlask.Drink(HealingFlask.Status.HEALED, 8), flask.drink(health));
        assertEquals(100, health.current());
        assertEquals(2, flask.charges());
    }

    @Test
    void emptyFlaskCannotHealAndRefillRestoresOnlyCharges() {
        var flask = HealingFlask.starter();
        var health = new ResourcePool(100);
        health.drain(90);
        for (int i = 0; i < 3; i++) {
            assertEquals(25, flask.drink(health).recovered());
            for (int tick = 0; tick < 12; tick++) flask.step();
        }
        assertEquals(0, flask.charges());
        assertEquals(HealingFlask.Status.EMPTY, flask.drink(health).status());
        assertEquals(85, health.current());
        assertEquals(3, flask.refill());
        assertEquals(0, flask.refill());
        assertEquals(85, health.current());
        assertEquals(15, flask.drink(health).recovered());
    }

    @Test
    void cooldownIsSharedByStatusAndDrinkingAndBlocksUntilFinalTick() {
        var flask = HealingFlask.starter();
        var health = new ResourcePool(100);
        health.drain(60);
        assertEquals(HealingFlask.Status.HEALED, flask.drink(health).status());
        for (int tick = 0; tick < 11; tick++) flask.step();
        assertTrue(flask.cooldownFraction() > 0f);
        assertEquals(HealingFlask.Status.COOLDOWN, flask.status(health));
        assertEquals(HealingFlask.Status.COOLDOWN, flask.drink(health).status());
        assertEquals(65, health.current());
        assertEquals(2, flask.charges());
        flask.step();
        assertEquals(0f, flask.cooldownFraction());
        assertEquals(HealingFlask.Status.HEALED, flask.drink(health).status());
    }

    @Test
    void flaskCannotReviveFallenRowan() {
        var flask = HealingFlask.starter();
        var health = new ResourcePool(100);
        health.drain(100);
        assertEquals(HealingFlask.Status.DOWN, flask.drink(health).status());
        assertEquals(3, flask.charges());
        assertEquals(0, health.current());
    }
}
