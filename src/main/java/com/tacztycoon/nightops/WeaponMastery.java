package com.tacztycoon.nightops;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.advancement.TycoonTrigger;
import com.tacztycoon.compat.TaczCompat;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Every gun counts the kills made with it and earns Bronze, Silver, Gold and Diamond mastery. */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID)
public final class WeaponMastery {
    public static final String TAG = "TycoonKills";
    public static final int[] THRESHOLDS = {25, 100, 250, 750};
    public static final int[] COLORS = {0xCD7F32, 0xD8DDE2, 0xFFCC33, 0x5CF2F2};
    private static int logged;

    private WeaponMastery() {
    }

    public static int kills(ItemStack stack) {
        return stack.hasTag() ? stack.getTag().getInt(TAG) : 0;
    }

    /** 0 = none yet, 1 = Bronze ... 4 = Diamond. */
    public static int rank(int kills) {
        int r = 0;
        for (int t : THRESHOLDS) {
            if (kills >= t) {
                r++;
            }
        }
        return r;
    }

    /** Extra damage a gun deals for its mastery: Silver +3%, Gold +6%, Diamond +10%. */
    public static float damageBonus(ItemStack gun) {
        if (!TycoonConfig.COMMON.masteryEnabled.get()) {
            return 0.0F;
        }
        return switch (rank(kills(gun))) {
            case 2 -> 0.03F;
            case 3 -> 0.06F;
            case 4 -> 0.10F;
            default -> 0.0F;
        };
    }

    public static Component rankName(int rank) {
        return Component.translatable("mastery.tacztycoon.rank." + (rank - 1))
                .withStyle(s -> s.withColor(TextColor.fromRgb(COLORS[rank - 1])).withBold(rank == 4));
    }

    @SubscribeEvent
    public static void onKill(LivingDeathEvent event) {
        if (!TycoonConfig.COMMON.masteryEnabled.get() || !(event.getSource().getEntity() instanceof ServerPlayer player)
                || event.getEntity() instanceof Player || event.getEntity() == player) {
            return;
        }
        ItemStack gun = player.getMainHandItem();
        if (!TaczCompat.isGun(gun)) {
            return;
        }
        int before = kills(gun);
        int after = before + 1;
        gun.getOrCreateTag().putInt(TAG, after);
        int r0 = rank(before), r1 = rank(after);
        if (r1 > r0) {
            player.displayClientMessage(Component.translatable("mastery.tacztycoon.ranked_up", TaczCompat.chatName(gun), rankName(r1), after)
                    .withStyle(ChatFormatting.GRAY), false);
            player.playNotifySound(ModSounds.RANK_UP.get(), SoundSource.PLAYERS, 0.8F, 1.2F);
            TycoonTrigger.fire(player, "mastery", r1 + 0L);
            if (logged++ < 5) {
                TaczTycoon.LOGGER.info("TaCZ Tycoon: {}'s gun reached mastery {} at {} kills", player.getName().getString(), r1, after);
            }
        }
    }
}
