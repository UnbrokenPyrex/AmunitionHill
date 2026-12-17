package com.dusklegion.registry;

import com.dusklegion.DuskLegion;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class DLSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, DuskLegion.MODID);

    public static final RegistryObject<SoundEvent> BIND_CHANNEL = reg("bind_channel");
    public static final RegistryObject<SoundEvent> BIND_SUCCESS = reg("bind_success");
    public static final RegistryObject<SoundEvent> BIND_FAIL = reg("bind_fail");
    public static final RegistryObject<SoundEvent> LEVEL_UP = reg("level_up");
    public static final RegistryObject<SoundEvent> SUMMON = reg("summon");
    public static final RegistryObject<SoundEvent> DISMISS = reg("dismiss");
    public static final RegistryObject<SoundEvent> ECHO = reg("echo");
    public static final RegistryObject<SoundEvent> RANK_UP = reg("rank_up");
    public static final RegistryObject<SoundEvent> UI_CLICK = reg("ui_click");

    private DLSounds() {
    }

    private static RegistryObject<SoundEvent> reg(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(DuskLegion.id(name)));
    }
}
