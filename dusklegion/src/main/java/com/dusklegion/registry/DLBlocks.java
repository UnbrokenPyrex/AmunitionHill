package com.dusklegion.registry;

import com.dusklegion.DuskLegion;
import com.dusklegion.block.ManaCrystalClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Dusk Legion's blocks: the mana crystals that grow in the gates. */
public final class DLBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, DuskLegion.MODID);

    /** Grows on a gate's walls, floors and roofs: the one thing in a dungeon a pickaxe can take. */
    public static final RegistryObject<Block> MANA_CRYSTAL_CLUSTER = BLOCKS.register("mana_crystal_cluster",
            () -> new ManaCrystalClusterBlock(7, 3, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).forceSolidOn().noOcclusion()
                    .sound(SoundType.AMETHYST_CLUSTER).strength(1.8F).lightLevel(s -> 7).requiresCorrectToolForDrops()
                    .pushReaction(PushReaction.DESTROY)));
    /** Nine crystals pressed together: it glows. */
    public static final RegistryObject<Block> MANA_CRYSTAL_BLOCK = BLOCKS.register("mana_crystal_block",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).sound(SoundType.AMETHYST).strength(1.5F)
                    .lightLevel(s -> 11).requiresCorrectToolForDrops()));

    /** What a player may break inside a dungeon (everything else there is held fast). */
    public static final net.minecraft.tags.TagKey<Block> GATE_MINABLE = net.minecraft.tags.BlockTags.create(DuskLegion.id("gate_minable"));

    private DLBlocks() {
    }
}
