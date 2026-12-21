package com.dusklegion.mixin;

import com.dusklegion.client.RadarFilter;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The same for older versions of Xaero's Minimap. */
@Pseudo
@Mixin(targets = "xaero.common.minimap.radar.MinimapRadar", remap = false)
public abstract class XaeroLegacyRadarMixin {
    @Redirect(method = "updateRadar", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;entitiesForRendering()Ljava/lang/Iterable;", remap = true), require = 0)
    private Iterable<Entity> dusklegion$hideShadows(ClientLevel level) {
        return RadarFilter.wrap(level.entitiesForRendering());
    }
}
