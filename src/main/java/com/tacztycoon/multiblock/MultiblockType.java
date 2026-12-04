package com.tacztycoon.multiblock;

import com.tacztycoon.machine.MachineType;

import javax.annotation.Nullable;

/**
 * The super machines: a 3x3x3 frame of Gunmetal Casings, Arms Machinery and Power Coils built around one of the
 * ordinary machines, formed with the Gunsmith Wrench. They run the same recipes as that machine, several at a time
 * and faster, from a much bigger energy buffer.
 */
public enum MultiblockType {
    INDUSTRIAL_FOUNDRY("industrial_foundry", MachineType.ARMS_FOUNDRY, 4, 2.0F, 0.8D),
    PRECISION_LATHE("precision_lathe", MachineType.RIFLING_LATHE, 4, 2.0F, 0.8D),
    AMMUNITION_PLANT("ammunition_plant", MachineType.CARTRIDGE_LOADER, 8, 2.0F, 0.75D),
    ASSEMBLY_LINE("assembly_line", MachineType.ARMS_FABRICATOR, 2, 3.0F, 0.8D);

    public static final int CAPACITY = 2_000_000;
    public static final int MAX_RECEIVE = 50_000;

    public final String id;
    public final MachineType machine;
    public final int parallel;
    public final float speed;
    public final double energy;

    MultiblockType(String id, MachineType machine, int parallel, float speed, double energy) {
        this.id = id;
        this.machine = machine;
        this.parallel = parallel;
        this.speed = speed;
        this.energy = energy;
    }

    @Nullable
    public static MultiblockType of(@Nullable MachineType machine) {
        for (MultiblockType t : values()) {
            if (t.machine == machine) {
                return t;
            }
        }
        return null;
    }
}
