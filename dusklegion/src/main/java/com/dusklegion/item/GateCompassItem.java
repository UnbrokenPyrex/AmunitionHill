package com.dusklegion.item;

import com.dusklegion.data.HunterRank;
import com.dusklegion.gate.Dungeon;
import com.dusklegion.gate.DungeonData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.List;

/**
 * A Gate Compass: use it to learn where the nearest open gate is (its rank, the level it is meant for, how far and which
 * way), and a trail of its colour points the way for a few seconds.
 */
public class GateCompassItem extends Item {
    private static final String[] DIRS = {"south", "south_west", "west", "north_west", "north", "north_east", "east", "south_east"};

    public GateCompassItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp)) {
            return InteractionResultHolder.success(stack);
        }
        sp.getCooldowns().addCooldown(this, 40);
        String dim = sp.level().dimension().location().toString();
        // a beast's trophy in the other hand tunes it to the kinds of gate that beast comes from
        java.util.List<com.dusklegion.gate.GateType> tuned = sp.getOffhandItem().getItem() instanceof TrophyItem ti ? ti.gates() : null;
        Dungeon best = null;
        double bestD = Double.MAX_VALUE;
        for (Dungeon d : DungeonData.get(sp.server).dungeons.values()) {
            if (d.closed || d.cleared || !d.gateDim.equals(dim) || (tuned != null && !tuned.contains(d.type))) {
                continue;
            }
            double dd = d.gatePos.distSqr(sp.blockPosition());
            if (dd < bestD) {
                bestD = dd;
                best = d;
            }
        }
        if (best == null) {
            sp.displayClientMessage(Component.translatable(tuned != null ? "message.dusklegion.compass_none_tuned" : "message.dusklegion.compass_none")
                    .withStyle(ChatFormatting.GRAY), true);
            return InteractionResultHolder.success(stack);
        }
        Vec3 to = Vec3.atCenterOf(best.gatePos).subtract(sp.position());
        double yaw = Math.toDegrees(Math.atan2(-to.x, to.z));
        String dir = DIRS[Math.floorMod((int) Math.round(yaw / 45.0D), 8)];
        int dist = (int) Math.sqrt(bestD);
        sp.displayClientMessage(Component.translatable("message.dusklegion.compass", HunterRank.LETTERS[best.tier.ordinal()],
                Component.translatable(best.type.langKey()), best.tier.level, dist,
                Component.translatable("direction.dusklegion." + dir)).withStyle(ChatFormatting.AQUA), true);
        int c = best.tier.color;
        DustParticleOptions dust = new DustParticleOptions(new Vector3f((c >> 16 & 255) / 255.0F, (c >> 8 & 255) / 255.0F, (c & 255) / 255.0F), 1.2F);
        Vec3 step = to.multiply(1.0D, 0.0D, 1.0D).normalize();
        for (int i = 2; i < 14; i++) {
            sp.serverLevel().sendParticles(sp, dust, true, sp.getX() + step.x * i, sp.getEyeY() - 0.4D, sp.getZ() + step.z * i, 3, 0.05D, 0.05D, 0.05D, 0.0D);
        }
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.dusklegion.gate_compass.tip").withStyle(ChatFormatting.GRAY));
    }
}
