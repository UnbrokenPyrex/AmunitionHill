package com.tacztycoon.machine;

import net.minecraftforge.energy.EnergyStorage;

/** Forge Energy buffer that tells its owner when it changes (so the block entity gets saved). */
public class TycoonEnergyStorage extends EnergyStorage {
    private final Runnable onChange;

    public TycoonEnergyStorage(int capacity, int maxReceive, int maxExtract, Runnable onChange) {
        super(capacity, maxReceive, maxExtract);
        this.onChange = onChange;
    }

    @Override
    public int receiveEnergy(int maxReceive, boolean simulate) {
        int r = super.receiveEnergy(maxReceive, simulate);
        if (r > 0 && !simulate) {
            onChange.run();
        }
        return r;
    }

    @Override
    public int extractEnergy(int maxExtract, boolean simulate) {
        int r = super.extractEnergy(maxExtract, simulate);
        if (r > 0 && !simulate) {
            onChange.run();
        }
        return r;
    }

    /** Internal use: spend energy regardless of maxExtract. */
    public int consume(int amount) {
        int used = Math.min(energy, Math.max(0, amount));
        energy -= used;
        if (used > 0) {
            onChange.run();
        }
        return used;
    }

    /** Internal use: add energy regardless of maxReceive. */
    public int generate(int amount) {
        int added = Math.min(capacity - energy, Math.max(0, amount));
        energy += added;
        if (added > 0) {
            onChange.run();
        }
        return added;
    }

    public void setEnergy(int value) {
        energy = Math.max(0, Math.min(capacity, value));
    }
}
