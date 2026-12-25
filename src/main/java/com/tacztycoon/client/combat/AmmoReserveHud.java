package com.tacztycoon.client.combat;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.compat.TaczCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/**
 * TaCZ's gun HUD shows the reserve ammo in the pockets only, so rounds kept in a backpack or an Ammo Pouch (which do feed
 * the gun, see {@code BackpackAmmo}) did not show. The server sends how many there are; after TaCZ draws its HUD this adds
 * them to the count it keeps for the next frame (TaCZ formats that count before it recounts the pockets, so the total is
 * what every frame shows). If that count cannot be found (another TaCZ version), a small "+N" is drawn under the HUD.
 */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID, value = Dist.CLIENT)
public final class AmmoReserveHud {
    private static final ResourceLocation TACZ_HUD = new ResourceLocation("tacz", "tac_gun_hud_overlay");
    private static final int MAX = 9999;
    private static int reserve;
    private static boolean looked;
    @Nullable
    private static Field count;
    @Nullable
    private static Field stamp;
    /** What this last wrote into TaCZ's count, what TaCZ had counted itself then, and TaCZ's recount time then. */
    private static int lastSet = Integer.MIN_VALUE;
    private static int lastBase;
    private static long lastStamp = Long.MIN_VALUE;
    private static int logged;

    private AmmoReserveHud() {
    }

    public static void set(int rounds) {
        reserve = Math.max(0, Math.min(MAX, rounds));
    }

    public static int reserve() {
        return reserve;
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        reserve = 0;
        lastSet = Integer.MIN_VALUE;
        lastStamp = Long.MIN_VALUE;
    }

    @SubscribeEvent
    public static void onOverlay(RenderGuiOverlayEvent.Post event) {
        if (!TACZ_HUD.equals(event.getOverlay().id())) {
            return;
        }
        if (!looked) {
            looked = true;
            find();
        }
        Field f = count;
        if (f == null) {
            fallback(event);
            return;
        }
        try {
            int v = f.getInt(null);
            long ts = stamp != null ? stamp.getLong(null) : 0L;
            // TaCZ recounted the pockets since the last frame (its count or its time changed): that is the new base
            boolean fresh = v != lastSet || ts != lastStamp;
            int base = fresh ? v : lastBase;
            int shown = base >= MAX || reserve <= 0 ? base : (int) Math.min(MAX, (long) base + reserve);
            if (shown != v) {
                f.setInt(null, shown);
            }
            lastSet = shown;
            lastBase = base;
            lastStamp = ts;
            if (shown != base && logged < 3) {
                logged++;
                TaczTycoon.LOGGER.info("TaCZ Tycoon HUD: {} rounds in backpacks and pouches added to the TaCZ reserve count ({} -> {})",
                        reserve, base, shown);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            TaczTycoon.LOGGER.warn("TaCZ Tycoon HUD: cannot add backpack ammo to the TaCZ count, showing it apart ({})", e.getMessage());
            count = null;
        }
    }

    private static void find() {
        try {
            Class<?> hud = Class.forName("com.tacz.guns.client.gui.overlay.GunHudOverlay");
            Field c = hud.getDeclaredField("cacheInventoryAmmoCount");
            if (c.getType() != int.class || !Modifier.isStatic(c.getModifiers())) {
                throw new NoSuchFieldException("cacheInventoryAmmoCount is not a static int");
            }
            c.setAccessible(true);
            count = c;
            try {
                Field t = hud.getDeclaredField("checkAmmoTimestamp");
                if (t.getType() == long.class && Modifier.isStatic(t.getModifiers())) {
                    t.setAccessible(true);
                    stamp = t;
                }
            } catch (NoSuchFieldException ignored) {
                // without it a recount is told apart by the count changing
            }
            TaczTycoon.LOGGER.info("TaCZ Tycoon HUD: backpack and pouch ammo is added to the TaCZ reserve count");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            TaczTycoon.LOGGER.info("TaCZ Tycoon HUD: TaCZ's reserve count not found ({}), backpack ammo is shown apart", e.getMessage());
            count = null;
        }
    }

    /** "+N" under TaCZ's reserve number (TaCZ draws its numbers from the bottom right corner). */
    private static void fallback(RenderGuiOverlayEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (reserve <= 0 || mc.player == null || mc.options.hideGui || !TaczCompat.isGun(mc.player.getMainHandItem())) {
            return;
        }
        var g = event.getGuiGraphics();
        int w = event.getWindow().getGuiScaledWidth(), h = event.getWindow().getGuiScaledHeight();
        float x = w - 68 + mc.font.width("000") * 1.5f;
        g.pose().pushPose();
        g.pose().scale(0.8f, 0.8f, 1.0f);
        g.drawString(mc.font, "+" + reserve, x / 0.8f, (h - 34) / 0.8f, 0xAAAAAA, false);
        g.pose().popPose();
    }
}
