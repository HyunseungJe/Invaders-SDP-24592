package screen;

import entity.Ship;
import entity.ShipType;
import entity.item.ShieldItem;
import entity.item.ItemEffectContext;

/**
 * Standalone checks for the part of R1 that says only a shield-capable ship
 * may hold a shield. ShipType.isShieldCapable() existed but was never read,
 * so every ship could raise one.
 */
public final class ShipShieldRestrictionTest {

    private ShipShieldRestrictionTest() {
    }

    private static void check(final boolean condition, final String message) {
        if (!condition)
            throw new AssertionError(message);
    }

    public static void main(final String[] args) {
        checkOnlyTheTankIsShieldCapable();
        checkShieldItemOnlyWorksOnAShieldCapableShip();
        checkShipRefusesAShieldItCannotHold();

        System.out.println("Ship shield restriction checks passed.");
    }

    /** The capability comes from the ship table, so pin what it says. */
    private static void checkOnlyTheTankIsShieldCapable() {
        check(ShipType.TANK.isShieldCapable(),
                "The Heavy Tank is the shield-capable ship");
        check(!ShipType.STANDARD.isShieldCapable(),
                "The Standard Ship is not shield-capable");
        check(!ShipType.SPEEDSTER.isShieldCapable(),
                "The Speedster is not shield-capable");
    }
    /**
     * The Energy Shield item is the shield players actually pick up in play,
     * and the capability guard on Ship must still honor the same rule.
     */
    private static void checkShieldItemOnlyWorksOnAShieldCapableShip() {
        Ship tank = new Ship(100, 100, ShipType.TANK);
        new ShieldItem(0, 0).applyEffect(new ItemEffectContext(tank));
        check(tank.isShieldActive(),
            "The Energy Shield item works on the Heavy Tank");

        Ship standard = new Ship(100, 100, ShipType.STANDARD);
        new ShieldItem(0, 0).applyEffect(new ItemEffectContext(standard));
        check(!standard.isShieldActive(),
            "The Energy Shield item does nothing on the Standard Ship");

        Ship speedster = new Ship(100, 100, ShipType.SPEEDSTER);
        new ShieldItem(0, 0).applyEffect(new ItemEffectContext(speedster));
        check(!speedster.isShieldActive(),
            "The Energy Shield item does nothing on the Speedster");
    }

    /**
     * The guard sits in Ship.setShieldActive itself, so a future item or
     * buff that raises the Energy Shield cannot get round the rule.
     */
    private static void checkShipRefusesAShieldItCannotHold() {
        Ship standard = new Ship(100, 100, ShipType.STANDARD);
        standard.setShieldActive(true);
        check(!standard.isShieldActive(),
                "Ship.setShieldActive(true) is ignored on the Standard Ship");

        Ship tank = new Ship(100, 100, ShipType.TANK);
        tank.setShieldActive(true);
        check(tank.isShieldActive(), "The Heavy Tank can raise it");
        tank.setShieldActive(false);
        check(!tank.isShieldActive(), "and turning it off always works");
    }
}
