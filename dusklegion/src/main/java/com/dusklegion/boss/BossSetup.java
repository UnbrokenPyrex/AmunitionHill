package com.dusklegion.boss;

import com.dusklegion.DuskLegion;
import com.dusklegion.registry.DLEntities;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = DuskLegion.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class BossSetup {
    private BossSetup() {
    }

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(DLEntities.PALE_KNIGHT.get(), PaleKnight.attributes().build());
        event.put(DLEntities.SUNSCARRED.get(), Sunscarred.attributes().build());
        event.put(DLEntities.HOLLOW_CHOIR.get(), HollowChoir.attributes().build());
        event.put(DLEntities.RED_MAW.get(), RedMaw.attributes().build());
        event.put(DLEntities.NHAAL.get(), Nhaal.attributes().build());
        event.put(DLEntities.GATE_WATCHER.get(), GateWatcher.attributes().build());
        DLEntities.BEASTS.forEach((k, t) -> event.put(t.get(), com.dusklegion.beast.GateBeast.attributes(k).build()));
    }
}
