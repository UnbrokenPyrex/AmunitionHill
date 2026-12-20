package com.tacztycoon.registry;

import com.tacztycoon.TaczTycoon;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Tycoon's own sounds (assets/tacztycoon/sounds.json; the .ogg files are made by tools/sounds.py). Guns keep TaCZ's. */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, TaczTycoon.MODID);

    public static final RegistryObject<SoundEvent> MACHINE_RUN = reg("machine_run");
    public static final RegistryObject<SoundEvent> MULTIBLOCK_RUN = reg("multiblock_run");
    public static final RegistryObject<SoundEvent> MULTIBLOCK_FORM = reg("multiblock_form");
    public static final RegistryObject<SoundEvent> WRENCH = reg("wrench");
    public static final RegistryObject<SoundEvent> TURRET_TARGET = reg("turret_target");
    public static final RegistryObject<SoundEvent> TURRET_RELOAD = reg("turret_reload");
    public static final RegistryObject<SoundEvent> SALE = reg("sale");
    public static final RegistryObject<SoundEvent> RANK_UP = reg("rank_up");
    public static final RegistryObject<SoundEvent> ORDER_COMPLETE = reg("order_complete");
    public static final RegistryObject<SoundEvent> PRESTIGE = reg("prestige");
    public static final RegistryObject<SoundEvent> HORDE_SIREN = reg("horde_siren");
    public static final RegistryObject<SoundEvent> BOSS_ROAR = reg("boss_roar");
    public static final RegistryObject<SoundEvent> SHOCK_ZAP = reg("shock_zap");
    public static final RegistryObject<SoundEvent> VOID_BLINK = reg("void_blink");
    public static final RegistryObject<SoundEvent> SOUL_WAIL = reg("soul_wail");
    public static final RegistryObject<SoundEvent> DRAFTING = reg("drafting");
    public static final RegistryObject<SoundEvent> ENEMY_AIM = reg("enemy_aim");
    public static final RegistryObject<SoundEvent> ENEMY_LOCK = reg("enemy_lock");
    public static final RegistryObject<SoundEvent> ENEMY_CALLOUT = reg("enemy_callout");
    public static final RegistryObject<SoundEvent> TANK_CANNON = reg("tank_cannon");
    public static final RegistryObject<SoundEvent> AUTOCANNON = reg("autocannon");
    public static final RegistryObject<SoundEvent> VEHICLE_MG = reg("vehicle_mg");
    public static final RegistryObject<SoundEvent> ENGINE_DIESEL = reg("engine_diesel");
    public static final RegistryObject<SoundEvent> ENGINE_TANK = reg("engine_tank");
    // vehicles, from outside recordings (see SOUND_CREDITS.md)
    public static final RegistryObject<SoundEvent> ENGINE_TANK_DRIVE = reg("engine_tank_drive");
    public static final RegistryObject<SoundEvent> ENGINE_DIESEL_DRIVE = reg("engine_diesel_drive");
    public static final RegistryObject<SoundEvent> ENGINE_TRUCK = reg("engine_truck");
    public static final RegistryObject<SoundEvent> TRACKS = reg("tracks");
    public static final RegistryObject<SoundEvent> TURRET_SERVO = reg("turret_servo");
    public static final RegistryObject<SoundEvent> VEHICLE_HMG = reg("vehicle_hmg");
    public static final RegistryObject<SoundEvent> CANNON_RELOAD = reg("cannon_reload");
    public static final RegistryObject<SoundEvent> SHELL_EXPLODE = reg("shell_explode");
    public static final RegistryObject<SoundEvent> ARMOR_HIT = reg("armor_hit");
    public static final RegistryObject<SoundEvent> RICOCHET = reg("ricochet");
    public static final RegistryObject<SoundEvent> VEHICLE_EXPLODE = reg("vehicle_explode");
    public static final RegistryObject<SoundEvent> HELI_ROTOR = reg("heli_rotor");
    public static final RegistryObject<SoundEvent> RADIO = reg("radio");
    public static final RegistryObject<SoundEvent> JET_FLYBY = reg("jet_flyby");
    public static final RegistryObject<SoundEvent> ARTILLERY_INCOMING = reg("artillery_incoming");
    public static final RegistryObject<SoundEvent> AIRSTRIKE_BLAST = reg("airstrike_blast");
    public static final RegistryObject<SoundEvent> UAV_PING = reg("uav_ping");
    public static final RegistryObject<SoundEvent> FLASHLIGHT_CLICK = reg("flashlight_click");
    public static final RegistryObject<SoundEvent> HEARTBEAT = reg("heartbeat");
    public static final RegistryObject<SoundEvent> PING = reg("ping");
    /** Streamed; made by tools/music.py. */
    public static final RegistryObject<SoundEvent> HORDE_MUSIC = reg("music.horde_night");

    private ModSounds() {
    }

    private static RegistryObject<SoundEvent> reg(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(TaczTycoon.id(name)));
    }
}
