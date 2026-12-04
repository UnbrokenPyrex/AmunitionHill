package com.tacztycoon.item;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.multiblock.MultiblockCoreBlockEntity;
import com.tacztycoon.multiblock.MultiblockPartBlockEntity;
import com.tacztycoon.multiblock.MultiblockStructure;
import com.tacztycoon.registry.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.List;

/**
 * The Gunsmith Wrench: this mod's engineer's hammer. Hit the middle Arms Machinery of a finished frame to form a
 * multiblock; hit a formed one for its status; turn Tycoon machines; sneak-hit one to pick it up. Also a crafting
 * tool: ingots + wrench = sheets (it takes a little wear each time).
 */
public class GunsmithWrenchItem extends Item {
    public GunsmithWrenchItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        Player player = ctx.getPlayer();
        if (level.isClientSide) {
            return isOurs(state) || state.getBlock() instanceof com.tacztycoon.multiblock.MultiblockPartBlock
                    ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        // a formed multiblock: report
        MultiblockCoreBlockEntity core = null;
        int port = MultiblockPartBlockEntity.NONE;
        if (level.getBlockEntity(pos) instanceof MultiblockPartBlockEntity part) {
            core = part.core();
            port = part.port();
        } else if (level.getBlockEntity(pos) instanceof MultiblockCoreBlockEntity c) {
            core = c;
        }
        if (core != null) {
            if (player != null) {
                player.displayClientMessage(MultiblockStructure.describe(core, port), false);
            }
            return InteractionResult.CONSUME;
        }
        // the middle Arms Machinery of a frame: form it
        if (state.is(ModBlocks.ARMS_MACHINERY.get())) {
            Component problem = MultiblockStructure.tryForm(level, pos, ctx.getClickedFace());
            if (player != null) {
                if (problem == null) {
                    player.displayClientMessage(Component.translatable("message.tacztycoon.multiblock.formed",
                            level.getBlockState(pos.relative(ctx.getClickedFace().getOpposite())).getBlock().getName())
                            .withStyle(ChatFormatting.GREEN), true);
                    ctx.getItemInHand().hurtAndBreak(1, player, p -> p.broadcastBreakEvent(ctx.getHand()));
                    if (level.getServer() != null) {
                        com.tacztycoon.tablet.MachineIndex.get(level.getServer())
                                .claim(level, pos.relative(ctx.getClickedFace().getOpposite()), player.getUUID());
                    }
                } else {
                    player.displayClientMessage(problem.copy().withStyle(ChatFormatting.RED), true);
                }
            }
            return InteractionResult.CONSUME;
        }
        if (!isOurs(state)) {
            return InteractionResult.PASS;
        }
        // sneak: pick the block up (it drops as an item, contents included)
        if (player != null && player.isShiftKeyDown()) {
            level.playSound(null, pos, com.tacztycoon.registry.ModSounds.WRENCH.get(), SoundSource.BLOCKS, 1.0F, 0.8F);
            level.destroyBlock(pos, true, player);
            return InteractionResult.CONSUME;
        }
        // a turret: report instead of turning it (it turns by itself)
        if (level.getBlockEntity(pos) instanceof com.tacztycoon.turret.SentryTurretBlockEntity turret) {
            if (player != null) {
                player.displayClientMessage(Component.translatable("message.tacztycoon.turret_report",
                        turret.ownerName().isEmpty() ? "-" : turret.ownerName(), turret.kills(),
                        Component.translatable("gui.tacztycoon.turret.status." + turret.status()),
                        String.format(java.util.Locale.ROOT, "%,d", turret.energy().getEnergyStored()),
                        turret.redstone().label()).withStyle(ChatFormatting.GOLD), false);
            }
            level.playSound(null, pos, com.tacztycoon.registry.ModSounds.WRENCH.get(), SoundSource.BLOCKS, 0.6F, 1.3F);
            return InteractionResult.CONSUME;
        }
        // turn it a quarter clockwise
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            level.setBlock(pos, state.setValue(BlockStateProperties.HORIZONTAL_FACING,
                    state.getValue(BlockStateProperties.HORIZONTAL_FACING).getClockWise()), Block.UPDATE_ALL);
            level.playSound(null, pos, com.tacztycoon.registry.ModSounds.WRENCH.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return InteractionResult.CONSUME;
    }

    /** Tycoon blocks the wrench turns and picks up (not ores, fluids or the multiblock pieces). */
    private static boolean isOurs(BlockState state) {
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        if (id == null || !TaczTycoon.MODID.equals(id.getNamespace())) {
            return false;
        }
        String p = id.getPath();
        return !p.contains("ore") && !p.contains("molten") && !p.equals("chlorophyte_block") && !p.equals("multiblock_part");
    }

    @Override
    public boolean hasCraftingRemainingItem(ItemStack stack) {
        return true;
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        ItemStack worn = stack.copy();
        worn.setDamageValue(worn.getDamageValue() + 1);
        return worn.getDamageValue() >= worn.getMaxDamage() ? ItemStack.EMPTY : worn;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        for (int i = 1; i <= 4; i++) {
            lines.add(Component.translatable("item.tacztycoon.gunsmith_wrench.line" + i).withStyle(ChatFormatting.GRAY));
        }
    }
}
