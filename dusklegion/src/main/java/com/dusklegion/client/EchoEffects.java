package com.dusklegion.client;

import com.dusklegion.echo.EchoEntity;
import com.dusklegion.registry.DLParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/** The air round an echo: ash rising off it, embers spiralling up, faster while it is being bound. */
public final class EchoEffects {
    private EchoEffects() {
    }

    public static void tick(EchoEntity echo) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) {
            return;
        }
        float fade = echo.fade(0.0F);
        boolean binding = echo.channelling();
        // unbound, it is a small quiet thing: one ember every few ticks, close in
        int n = binding ? 3 : (echo.tickCount % 6 == 0 && fade <= 0.75F ? 1 : 0);
        double h = binding ? 1.2D : 0.5D;
        for (int i = 0; i < n; i++) {
            double a = echo.tickCount * 0.35D + i * 2.1D;
            double r = binding ? 0.9D - (echo.tickCount % 20) * 0.03D : 0.22D;
            mc.level.addParticle(DLParticles.EMBER.get(), echo.getX() + Mth.cos((float) a) * r, echo.getY() + mc.level.random.nextDouble() * 0.3D,
                    echo.getZ() + Mth.sin((float) a) * r, 0.0D, binding ? 0.09D : 0.04D, 0.0D);
        }
        if (mc.level.random.nextInt(binding ? 1 : 8) == 0) {
            mc.level.addParticle(DLParticles.ASH.get(), echo.getX() + (mc.level.random.nextDouble() - 0.5D) * (binding ? 0.6D : 0.25D),
                    echo.getY() + mc.level.random.nextDouble() * h, echo.getZ() + (mc.level.random.nextDouble() - 0.5D) * (binding ? 0.6D : 0.25D), 0.0D, 0.02D, 0.0D);
        }
    }
}
