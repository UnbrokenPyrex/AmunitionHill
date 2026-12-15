package com.tacztycoon.defence;

import com.tacztycoon.TaczTycoon;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Block tags and damage types for base defence. */
public final class DefenceTags {
    /** Doors horde zombies never break (iron doors, the steel gate). They never break anything but doors anyway. */
    public static final TagKey<Block> HORDE_PROOF = BlockTags.create(TaczTycoon.id("horde_proof"));
    /** Doors horde zombies take four times as long to break (empty by default, for pack makers). */
    public static final TagKey<Block> HORDE_TOUGH = BlockTags.create(TaczTycoon.id("horde_tough"));

    public static final ResourceKey<DamageType> BARBED_WIRE = ResourceKey.create(Registries.DAMAGE_TYPE, TaczTycoon.id("barbed_wire"));
    public static final ResourceKey<DamageType> CLAYMORE = ResourceKey.create(Registries.DAMAGE_TYPE, TaczTycoon.id("claymore"));

    public static DamageSource source(Level level, ResourceKey<DamageType> type) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type));
    }

    private DefenceTags() {
    }
}
