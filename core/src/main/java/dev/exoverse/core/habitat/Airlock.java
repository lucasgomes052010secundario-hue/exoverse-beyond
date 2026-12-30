package dev.exoverse.core.habitat;

/** Interlocked two-door airlock. Pumping recovers gas into the habitat instead of venting it. */
public final class Airlock {
    public enum State { PRESSURIZED, DEPRESSURIZING, VACUUM, PRESSURIZING, OVERRIDDEN }

    public final GasVolume chamber, habitat, outside;
    private State state = State.PRESSURIZED;
    private boolean innerOpen, outerOpen;
    public double pumpRate = 40; // mol/s

    public Airlock(GasVolume habitat, GasVolume chamber, GasVolume outside) {
        this.habitat = habitat; this.chamber = chamber; this.outside = outside;
    }
    public State state() { return state; }
    public boolean innerOpen() { return innerOpen; }
    public boolean outerOpen() { return outerOpen; }

    public boolean openInner() {
        if (state != State.OVERRIDDEN && (state != State.PRESSURIZED || outerOpen)) return false;
        return innerOpen = true;
    }
    public boolean openOuter() {
        if (state != State.OVERRIDDEN && (state != State.VACUUM || innerOpen)) return false;
        return outerOpen = true;
    }
    public void closeInner() { innerOpen = false; }
    public void closeOuter() { outerOpen = false; }

    public boolean cycleOut() {
        if (state != State.PRESSURIZED || innerOpen) return false;
        state = State.DEPRESSURIZING;
        return true;
    }
    public boolean cycleIn() {
        if (state != State.VACUUM || outerOpen) return false;
        state = State.PRESSURIZING;
        return true;
    }
    /** Emergency: disables the interlock. Deliberately irreversible until reset with both doors shut. */
    public void override() { state = State.OVERRIDDEN; }
    public boolean reset() {
        if (innerOpen || outerOpen) return false;
        state = chamber.pressure() > (habitat.pressure() * 0.5) ? State.PRESSURIZED : State.VACUUM;
        return true;
    }

    public void tick(double dt) {
        if (state == State.DEPRESSURIZING) {
            chamber.transferTo(habitat, pumpRate * dt);
            // Vent the last trace once the pump can no longer usefully recover it.
            if (chamber.pressure() < 1_000) {
                chamber.transferTo(outside, chamber.totalMoles());
                state = State.VACUUM;
            }
        } else if (state == State.PRESSURIZING) {
            double target = habitat.pressure();
            double needed = (target - chamber.pressure()) * chamber.volume / (GasVolume.R * habitat.temperature);
            habitat.transferTo(chamber, Math.min(pumpRate * dt, Math.max(0, needed)));
            if (chamber.pressure() >= habitat.pressure() - 500) state = State.PRESSURIZED;
        }
        if (innerOpen) GasVolume.flow(habitat, chamber, 2, dt);
        if (outerOpen) GasVolume.flow(chamber, outside, 2, dt);
    }
}
