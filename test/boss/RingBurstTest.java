package boss;

import java.util.List;

import entity.Boss;
import entity.BossBullet;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RingBurstTest {
    private static final double EPSILON = 1e-9;

    @Test
    void bossARingFiresEveryVolleyAtItsConfiguredSpeed() {
        SpecialAttack ring = BossAttackConfig.forType(Boss.BossType.BOSS_A)
                .getSpecialAttack();
        assertTrue(ring instanceof SpecialAttack.RingBurst);
        double baseSpeed = speed(fire(ring).get(0));
        assertTrue(baseSpeed > 0);

        for (int volley = 0; volley < 3; volley++)
            assertSpeed(fire(ring), baseSpeed);
        assertSpeed(new AttackPattern.SingleShot(baseSpeed)
                .fire(180, 80, 180, 400, 2), baseSpeed);
    }

    @Test
    void preservesRingDirectionsRotationAndBulletProperties() {
        SpecialAttack ring = new SpecialAttack.RingBurst(8000, 1000, 8, 3.5);
        assertRing(fire(ring), 3.5, 0);
        assertRing(fire(ring), 3.5, 22.5);
    }

    @Test
    void firedBulletsKeepTheirSpeed() {
        SpecialAttack ring = new SpecialAttack.RingBurst(8000, 1000, 8, 3.5);
        List<BossBullet> bullets = fire(ring);
        for (BossBullet bullet : bullets) bullet.update();
        assertSpeed(bullets, 3.5);
    }

    private static List<BossBullet> fire(SpecialAttack ring) {
        return ring.execute(180, 80, 180, 400, 2);
    }

    private static double speed(BossBullet bullet) {
        return Math.hypot(bullet.getSpeedX(), bullet.getSpeedY());
    }

    private static void assertSpeed(List<BossBullet> bullets, double expected) {
        assertTrue(!bullets.isEmpty());
        for (BossBullet bullet : bullets)
            assertEquals(expected, speed(bullet), EPSILON);
    }

    private static void assertRing(List<BossBullet> bullets, double speed,
            double offset) {
        assertEquals(8, bullets.size());
        for (int i = 0; i < bullets.size(); i++) {
            BossBullet bullet = bullets.get(i);
            double angle = Math.toRadians(offset + i * 45);
            assertEquals(Math.cos(angle) * speed, bullet.getSpeedX(), EPSILON);
            assertEquals(Math.sin(angle) * speed, bullet.getSpeedY(), EPSILON);
            assertEquals(180 - bullet.getWidth() / 2, bullet.getPositionX());
            assertEquals(80, bullet.getPositionY());
            assertEquals(2, bullet.getDamage());
            assertTrue(bullet.isSpecial());
        }
    }
}
