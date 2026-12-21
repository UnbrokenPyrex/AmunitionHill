package com.dusklegion.echo;

import com.dusklegion.DuskLegion;
import com.dusklegion.config.DLConfig;
import com.dusklegion.data.DuskData;
import com.dusklegion.data.Profile;
import com.dusklegion.registry.DLSounds;
import com.dusklegion.shadow.Shadows;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.UUID;

/** A kill by someone who can bind (or by their shadow) leaves an echo behind. */
@Mod.EventBusSubscriber(modid = DuskLegion.MODID)
public final class Echoes {
    private static int logged;

    private Echoes() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof Mob victim) || !(victim.level() instanceof ServerLevel level)
                || Shadows.isShadow(victim)) {
            return;
        }
        Entity killer = event.getSource().getEntity();
        ServerPlayer player = null;
        if (killer instanceof ServerPlayer sp) {
            player = sp;
        } else if (killer != null && Shadows.isShadow(killer)) {
            UUID owner = Shadows.owner(killer);
            player = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
        }
        if (player == null || player.level() != level) {
            return;
        }
        Profile p = DuskData.profile(level.getServer(), player.getUUID());
        if (!p.canBind() || !bindable(victim)) {
            return;
        }
        spawn(level, victim, player.getUUID());
    }

    public static boolean bindable(LivingEntity e) {
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(e.getType());
        return e instanceof Mob && id != null && !DLConfig.COMMON.unbindable.get().contains(id.toString())
                && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand);
    }

    /** An echo of the dead creature, holding its state. */
    public static EchoEntity spawn(ServerLevel level, Mob victim, UUID owner) {
        // a gate's creatures leave their gate strength behind: the echo holds the creature itself
        boolean master = com.dusklegion.gate.DungeonRun.isMaster(victim);
        com.dusklegion.gate.DungeonRun.strip(victim);
        CompoundTag nbt = snapshot(victim);
        String type = String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(victim.getType()));
        EchoEntity echo = new EchoEntity(level);
        echo.moveTo(victim.getX(), victim.getY(), victim.getZ(), victim.getYRot(), 0.0F);
        echo.snapshot = nbt;
        echo.maxHealth = victim.getMaxHealth();
        echo.boss = !master && com.dusklegion.progress.Ascension.isBoss(victim);
        CompoundTag look = new CompoundTag();
        for (String key : new String[]{"HandItems", "ArmorItems", "Size", "Variant", "variant", "Type", "VillagerData", "IsBaby", "Age"}) {
            if (nbt.contains(key)) {
                look.put(key, nbt.get(key).copy());
            }
        }
        echo.setup(type, master ? power(victim) * 0.6F : power(victim), owner, DLConfig.COMMON.echoSeconds.get() * 20, look, victim.getName().getString());
        level.addFreshEntity(echo);
        level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), DLSounds.ECHO.get(), SoundSource.PLAYERS, 0.9F, 1.0F);
        if (logged++ < 8) {
            DuskLegion.LOGGER.info("Dusk Legion: an echo of {} lingers at {}, {}, {} (power {})", type, Math.round(victim.getX()),
                    Math.round(victim.getY()), Math.round(victim.getZ()), Math.round(echo.power()));
        }
        return echo;
    }

    /** How strong a creature is to bind: its health, armour and bite, and a gun if it carries one. */
    public static float power(LivingEntity e) {
        float p = e.getMaxHealth();
        AttributeInstance armor = e.getAttribute(Attributes.ARMOR);
        if (armor != null) {
            p += (float) armor.getValue() * 1.5F;
        }
        AttributeInstance atk = e.getAttribute(Attributes.ATTACK_DAMAGE);
        if (atk != null) {
            p += (float) atk.getValue() * 2.0F;
        }
        ResourceLocation held = ForgeRegistries.ITEMS.getKey(e.getMainHandItem().getItem());
        if (held != null && held.getNamespace().equals("tacz")) {
            p += 15.0F;
        }
        return p;
    }

    /** The dead creature's state, made fit to stand up again: full health, no death, no old grudges or ties. */
    public static CompoundTag snapshot(LivingEntity e) {
        CompoundTag nbt = new CompoundTag();
        e.saveWithoutId(nbt);
        for (String key : new String[]{"UUID", "Pos", "Motion", "Rotation", "FallDistance", "Fire", "Air", "OnGround", "PortalCooldown",
                "DeathTime", "HurtTime", "HurtByTimestamp", "ActiveEffects", "active_effects", "Brain", "Passengers", "Leash",
                "AngerTime", "AngryAt", "DeathLootTable", "DeathLootTableSeed", "Health", "AbsorptionAmount", "LeftHanded", "Owner",
                "Sitting", "InLove", "LoveCause", "Tags", "TycoonWave", "Wave", "HordeWave", "Patrolling", "PatrolLeader", "PatrolTarget",
                "ConversionTime", "InWaterTime", "DrownedConversionTime", "Invulnerable", "SpawnData", "ForgeCaps"}) {
            nbt.remove(key);
        }
        nbt.putBoolean("PersistenceRequired", true);
        // a shadow drops nothing: neither its gear nor its loot
        nbt.put("HandDropChances", floats(0.0F, 0.0F));
        nbt.put("ArmorDropChances", floats(0.0F, 0.0F, 0.0F, 0.0F));
        return nbt;
    }

    private static net.minecraft.nbt.ListTag floats(float... values) {
        net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
        for (float v : values) {
            l.add(net.minecraft.nbt.FloatTag.valueOf(v));
        }
        return l;
    }
}
