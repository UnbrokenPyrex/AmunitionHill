package com.tacztycoon.client.vehicle;

import com.tacztycoon.vehicle.VehicleEntity;
import com.tacztycoon.vehicle.VehicleGeometry;
import com.tacztycoon.vehicle.VehicleType;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

import java.util.List;

/** Armour, fuel, speed, seat and each weapon's ammo while riding a vehicle; the cannon's reload bar. */
public class VehicleHud implements IGuiOverlay {
    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partialTick, int sw, int sh) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || !(mc.player.getVehicle() instanceof VehicleEntity v)) {
            return;
        }
        Font font = mc.font;
        int w = 150;
        List<VehicleGeometry.Weapon> weapons = v.weapons();
        int h = 52 + weapons.size() * 10;
        // top right, clear of the hotbar, hearts and food
        int x = sw - w - 6;
        int y = 6;
        g.fill(x, y, x + w, y + h, 0xA0101410);
        g.fill(x, y, x + 2, y + h, v.isZombie() ? 0xFFB03030 : 0xFF6B8F3A);
        g.drawString(font, Component.translatable("entity.tacztycoon." + v.type().id), x + 6, y + 4, 0xFFE8E0C8, false);
        int seat = v.seatOf(mc.player);
        String role = seat < v.seats().size() ? v.seats().get(seat).role() : "passenger";
        Component seatName = Component.translatable("vehicle.tacztycoon.seat." + role).withStyle(ChatFormatting.GRAY);
        g.drawString(font, seatName, x + w - 4 - font.width(seatName), y + 4, 0xFFAAAAAA, false);
        // armour and fuel bars
        float hp = v.getHealth() / v.type().maxHealth;
        bar(g, x + 6, y + 15, w - 12, hp, hp > 0.5F ? 0xFF5FB04A : hp > 0.25F ? 0xFFE0B23A : 0xFFD04030);
        g.drawString(font, Component.translatable("hud.tacztycoon.vehicle_armour", Math.round(v.getHealth()), Math.round(v.type().maxHealth)),
                x + 8, y + 16, 0xFFFFFFFF, false);
        if (v.needsFuel()) {
            float fuel = v.getFuel() / (float) v.type().fuelCapacity;
            bar(g, x + 6, y + 26, w - 12, fuel, fuel > 0.15F ? 0xFF4A7FB0 : 0xFFD04030);
            g.drawString(font, Component.translatable("hud.tacztycoon.vehicle_fuel", v.getFuel(), v.type().fuelCapacity),
                    x + 8, y + 27, 0xFFFFFFFF, false);
        } else {
            g.drawString(font, Component.translatable("hud.tacztycoon.vehicle_fuel_off"), x + 8, y + 27, 0xFF888888, false);
        }
        double kmh = Math.hypot(v.getX() - v.xo, v.getZ() - v.zo) * 20.0D * 3.6D;
        g.drawString(font, Component.translatable("hud.tacztycoon.vehicle_speed", Math.round(kmh)), x + 6, y + 39, 0xFFE8E0C8, false);
        int ly = y + 51;
        for (int i = 0; i < weapons.size(); i++) {
            VehicleGeometry.Weapon wp = weapons.get(i);
            VehicleType.Gun gun = VehicleType.Gun.of(wp.kind());
            Component name = Component.translatable(VehicleClient.weaponKey(wp));
            int ammo = v.ammo(i);
            boolean free = mc.player.getAbilities().instabuild || v.isZombie();
            int color = ammo > 0 || free ? 0xFFE8E0C8 : 0xFFD04030;
            g.drawString(font, name, x + 6, ly, color, false);
            String a = free ? "\u221e" : ammo + " / " + VehicleEntity.ammoCap(gun);
            g.drawString(font, a, x + w - 6 - font.width(a), ly, color, false);
            if (i == 0 && gun == VehicleType.Gun.CANNON && v.reload() > 0) {
                float r = 1.0F - v.reload() / (float) gun.cooldown;
                g.fill(x + 6, ly + 9, x + 6 + Math.round((w - 12) * r), ly + 10, 0xFFE0B23A);
            }
            ly += 10;
        }
        if (VehicleClient.crewsWeapon(mc.player, v) || v.getControllingPassenger() == mc.player) {
            Component hint = Component.translatable("hud.tacztycoon.vehicle_keys", VehicleClient.SWITCH_SEAT.getTranslatedKeyMessage())
                    .withStyle(ChatFormatting.GRAY);
            g.drawString(font, hint, sw - 6 - font.width(hint), y + h + 3, 0xFFAAAAAA, true);
        }
        // a simple gun sight for the gunner
        if (VehicleClient.crewsWeapon(mc.player, v) && mc.options.getCameraType().isFirstPerson()) {
            int cx = sw / 2, cy = sh / 2;
            int c = 0xC0E8E0C8;
            g.fill(cx - 14, cy, cx - 5, cy + 1, c);
            g.fill(cx + 6, cy, cx + 15, cy + 1, c);
            g.fill(cx, cy + 6, cx + 1, cy + 14, c);
        }
    }

    private static void bar(GuiGraphics g, int x, int y, int w, float f, int color) {
        g.fill(x, y, x + w, y + 9, 0xFF202420);
        g.fill(x, y, x + Math.round(w * Math.max(0, Math.min(1, f))), y + 9, color);
    }
}
