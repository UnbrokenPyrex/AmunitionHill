package com.dusklegion.mixin;

import com.dusklegion.client.RadarFilter;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Xaero's Minimap (and World Map) radar: shadows are left out of the entities it reads, so a legion is not mistaken for
 * a pack of hostiles on the map. Optional: without Xaero's mod this does nothing.
 */
@Pseudo
@Mixin(targets = "xaero.hud.minimap.radar.state.RadarStateUpdater", remap = false)
public abstract class XaeroRadarMixin {
    @Redirect(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;entitiesForRendering()Ljava/lang/Iterable;", remap = true), require = 0)
    private Iterable<Entity> dusklegion$hideShadows(ClientLevel level) {
        return RadarFilter.wrap(level.entitiesForRendering());
    }
}
