package com.tacztycoon.client.nightops;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.tacztycoon.TaczTycoon;
import com.tacztycoon.item.TacticalArmorItem;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client side of night operations: the Dead Fog closing in, and the night-vision goggles' green picture. */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID, value = Dist.CLIENT)
public final class NightOpsClient {
    public static volatile boolean fog;
    public static final KeyMapping NVG_KEY = new KeyMapping("key.tacztycoon.nvg", InputConstants.UNKNOWN.getValue(), "key.categories.tacztycoon");
    private static final ResourceLocation NVG_TEX = TaczTycoon.id("textures/gui/nvg.png");
    private static boolean nvgOff;
    private static float fogAmount;
    private static float fogAmountO;

    private NightOpsClient() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        fogAmountO = fogAmount;
        boolean want = fog && mc.level != null && mc.level.dimension() == Level.OVERWORLD;
        fogAmount = Mth.clamp(fogAmount + (want ? 0.01F : -0.02F), 0.0F, 1.0F);
        while (NVG_KEY.consumeClick()) {
            nvgOff = !nvgOff;
            if (mc.player != null) {
                mc.player.displayClientMessage(Component.translatable("key.tacztycoon.nvg").append(": ")
                        .append(Component.translatable(nvgOff ? "options.off" : "options.on")), true);
            }
        }
    }

    private static float amount(float pt) {
        return Mth.lerp(pt, fogAmountO, fogAmount);
    }

    @SubscribeEvent
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        float a = amount((float) event.getPartialTick());
        if (a <= 0.0F || event.getType() != FogType.NONE) {
            return;
        }
        float t = a * a * (3.0F - 2.0F * a);
        event.setNearPlaneDistance(Mth.lerp(t, event.getNearPlaneDistance(), 1.0F));
        event.setFarPlaneDistance(Mth.lerp(t, event.getFarPlaneDistance(), 20.0F));
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        float a = amount((float) event.getPartialTick());
        if (a <= 0.0F) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        // ClientLevel.getSkyDarken(pt) is the sky's brightness: 0.2 at midnight, 1.0 at noon
        float day = mc.level == null ? 1.0F : Mth.clamp((mc.level.getSkyDarken(1.0F) - 0.2F) / 0.8F, 0.0F, 1.0F);
        float g = 0.05F + 0.52F * day;
        event.setRed(Mth.lerp(a, event.getRed(), g));
        event.setGreen(Mth.lerp(a, event.getGreen(), g * 1.02F));
        event.setBlue(Mth.lerp(a, event.getBlue(), g * 1.08F));
    }

    /** Weapon mastery on a gun's tooltip: the name in its rank's colour, the kill count and the next rank. */
    @SubscribeEvent
    public static void onTooltip(net.minecraftforge.event.entity.player.ItemTooltipEvent event) {
        net.minecraft.world.item.ItemStack stack = event.getItemStack();
        if (!com.tacztycoon.compat.TaczCompat.isGun(stack)) {
            return;
        }
        int kills = com.tacztycoon.nightops.WeaponMastery.kills(stack);
        if (kills <= 0) {
            return;
        }
        int rank = com.tacztycoon.nightops.WeaponMastery.rank(kills);
        java.util.List<Component> lines = event.getToolTip();
        if (rank > 0 && !lines.isEmpty()) {
            int color = com.tacztycoon.nightops.WeaponMastery.COLORS[rank - 1];
            lines.set(0, lines.get(0).copy().withStyle(s -> s.withColor(net.minecraft.network.chat.TextColor.fromRgb(color))));
        }
        int at = Math.min(lines.size(), 1);
        if (rank > 0) {
            lines.add(at++, Component.translatable("mastery.tacztycoon.tooltip", com.tacztycoon.nightops.WeaponMastery.rankName(rank), kills)
                    .withStyle(net.minecraft.ChatFormatting.GRAY));
            int bonus = Math.round(com.tacztycoon.nightops.WeaponMastery.damageBonus(stack) * 100.0F);
            if (bonus > 0) {
                lines.add(at++, Component.translatable("mastery.tacztycoon.bonus", bonus).withStyle(net.minecraft.ChatFormatting.BLUE));
            }
        } else {
            lines.add(at++, Component.translatable("mastery.tacztycoon.tooltip_none", kills).withStyle(net.minecraft.ChatFormatting.GRAY));
        }
        if (rank < com.tacztycoon.nightops.WeaponMastery.THRESHOLDS.length) {
            lines.add(at, Component.translatable("mastery.tacztycoon.next", com.tacztycoon.nightops.WeaponMastery.rankName(rank + 1),
                    com.tacztycoon.nightops.WeaponMastery.THRESHOLDS[rank]).withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        }
    }

    /** True when the player wears a night-vision helmet, it works, and it is dark enough to need it. */
    private static boolean goggles(LocalPlayer p) {
        if (nvgOff || !(p.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof TacticalArmorItem armor) || !armor.nightVision()
                || !p.hasEffect(MobEffects.NIGHT_VISION)) {
            return false;
        }
        // the client does not keep the level's sky darkening up to date, so work the light out here
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return false;
        }
        net.minecraft.core.BlockPos pos = p.blockPosition().above();
        int block = mc.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, pos);
        int sky = mc.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, pos);
        float day = Mth.clamp((mc.level.getSkyDarken(1.0F) - 0.2F) / 0.8F, 0.0F, 1.0F);
        return Math.max(block, sky * day) < 7.0F;
    }

    public static final IGuiOverlay NVG_OVERLAY = (ForgeGui gui, GuiGraphics g, float pt, int w, int h) -> {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !mc.options.getCameraType().isFirstPerson() || !goggles(mc.player)) {
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        g.fill(0, 0, w, h, 0x3A18FF46);
        // fill() leaves blending off: switch it back on, or the tube texture is drawn opaque
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(NVG_TEX, 0, 0, w, h, 0.0F, 0.0F, 256, 256, 256, 256);
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    };
}
