package com.tacztycoon.machine;

import javax.annotation.Nullable;

/** The recipe-driven Tycoon machines. Slot coordinates are for the 176x166 machine screen. */
public enum MachineType {
    ARMS_FOUNDRY("arms_foundry", 40, new int[][]{{34, 30}, {52, 30}, {70, 30}}),
    RIFLING_LATHE("rifling_lathe", 30, new int[][]{{43, 30}, {61, 30}}),
    CARTRIDGE_LOADER("cartridge_loader", 20, new int[][]{{34, 30}, {52, 30}, {70, 30}}),
    /** Nine inputs since 7.32: a gun takes its blueprint, four kinds of part, springs, frame sheets and a signature item. */
    ARMS_FABRICATOR("arms_fabricator", 60, new int[][]{{34, 16}, {52, 16}, {70, 16}, {34, 34}, {52, 34}, {70, 34}, {34, 52}, {52, 52}, {70, 52}}),
    /** Builds vehicle kits from engines, armour plate, wheels or tracks and weapons: a 3x3 grid. */
    VEHICLE_BAY("vehicle_bay", 120, new int[][]{{34, 16}, {52, 16}, {70, 16}, {34, 34}, {52, 34}, {70, 34}, {34, 52}, {52, 52}, {70, 52}}),
    /** Breaks gun parts, casings, armour and scrap back down into metal. */
    ARMS_RECYCLER("arms_recycler", 30, new int[][]{{52, 30}}),
    /** Fills grenades, mines, shells and belts in batches. */
    ORDNANCE_PRESS("ordnance_press", 40, new int[][]{{34, 30}, {52, 30}, {70, 30}});

    public static final int OUTPUT_X = 124;
    public static final int OUTPUT_Y = 30;

    private final String id;
    private final int defaultEnergyPerTick;
    private final int[][] inputSlots;

    MachineType(String id, int defaultEnergyPerTick, int[][] inputSlots) {
        this.id = id;
        this.defaultEnergyPerTick = defaultEnergyPerTick;
        this.inputSlots = inputSlots;
    }

    public String id() {
        return id;
    }

    public int inputs() {
        return inputSlots.length;
    }

    public int defaultEnergyPerTick() {
        return defaultEnergyPerTick;
    }

    public int[] inputPos(int i) {
        return inputSlots[i];
    }

    @Nullable
    public static MachineType byId(String id) {
        for (MachineType t : values()) {
            if (t.id.equals(id)) {
                return t;
            }
        }
        return null;
    }
}
