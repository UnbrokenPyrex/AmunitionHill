package com.tacztycoon.machine;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Locale;

/** How a machine reacts to redstone: always run, run only with a signal, or run only without one. */
public enum RedstoneMode {
    IGNORED, HIGH, LOW;

    public boolean allows(boolean powered) {
        return this == IGNORED || (this == HIGH) == powered;
    }

    public RedstoneMode next() {
        return values()[(ordinal() + 1) % values().length];
    }

    public static RedstoneMode byId(int id) {
        return id >= 0 && id < values().length ? values()[id] : IGNORED;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Component label() {
        return Component.translatable("gui.tacztycoon.redstone." + key());
    }

    public Component description() {
        return Component.translatable("gui.tacztycoon.redstone." + key() + ".desc");
    }

    public ItemStack icon() {
        return new ItemStack(switch (this) {
            case IGNORED -> Items.GUNPOWDER;
            case HIGH -> Items.REDSTONE_TORCH;
            case LOW -> Items.REDSTONE;
        });
    }
}
