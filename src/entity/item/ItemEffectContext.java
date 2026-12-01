package entity.item;

import entity.OrbitalAnnihilator;
import entity.Ship;
import java.util.function.BooleanSupplier;

/** Context passed to an item when its effect is applied or removed. */
public final class ItemEffectContext {

    private final Ship ship;
    private final OrbitalAnnihilator annihilator;
    private final BooleanSupplier grenadeLauncher;

    public ItemEffectContext(final Ship ship) {
        this(ship, null, () -> false);
    }

    public ItemEffectContext(final Ship ship,
                             final OrbitalAnnihilator annihilator,
                             final BooleanSupplier grenadeLauncher) {
        this.ship = ship;
        this.annihilator = annihilator;
        this.grenadeLauncher = grenadeLauncher;
    }

    public Ship getShip() {
        return this.ship;
    }

    public OrbitalAnnihilator getAnnihilator() {
        return this.annihilator;
    }

    public boolean launchGrenade() {
        return this.grenadeLauncher.getAsBoolean();
    }
}
