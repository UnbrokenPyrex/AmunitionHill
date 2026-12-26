package com.dusklegion.progress;

import com.dusklegion.DuskLegion;
import com.dusklegion.config.DLConfig;
import com.dusklegion.data.DuskData;
import com.dusklegion.data.LegionRecord;
import com.dusklegion.data.Profile;
import com.dusklegion.data.Progression;
import com.dusklegion.data.Stat;
import com.dusklegion.network.DLNetwork;
import com.dusklegion.network.EventPacket;
import com.dusklegion.network.LegionPacket;
import com.dusklegion.network.ProfilePacket;
import com.dusklegion.registry.DLSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Experience, levels and stats: earning them, applying them, and telling the client. */
public final class Ascension {
    private static final UUID VIGOR_ID = UUID.fromString("4b7f2a8e-5d1c-4f0e-9a3b-6c2e1d0f7a11");
    private static final UUID SWIFT_ID = UUID.fromString("9c1e3b5d-7a2f-4e6b-8d0c-1f3a5b7c9e22");
    private static int logged;

    private Ascension() {
    }

    /** Experience a kill is worth: about a third of its health, far less for animals, more for bosses. */
    public static long killXp(LivingEntity victim) {
        float hp = victim.getMaxHealth();
        double xp = hp / 3.0D;
        if (!(victim instanceof net.minecraft.world.entity.monster.Enemy)) {
            xp *= 0.25D;
        }
        if (isBoss(victim)) {
            xp *= 3.0D;
        }
        if (victim.getPersistentData().getBoolean("dusklegion_spawner")) {
            xp *= 0.2D; // spawner farms climb slowly
        }
        return Math.max(1L, Math.round(xp * DLConfig.COMMON.xpRate.get()));
    }

    public static boolean isBoss(Entity e) {
        if (e instanceof net.minecraft.world.entity.boss.wither.WitherBoss || e instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon
                || e instanceof net.minecraft.world.entity.monster.warden.Warden || e instanceof net.minecraft.world.entity.monster.ElderGuardian) {
            return true;
        }
        String id = String.valueOf(net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(e.getType()));
        return id.endsWith("warlord") || id.endsWith("overlord") || e.getType().is(net.minecraftforge.common.Tags.EntityTypes.BOSSES);
    }

    public static void giveXp(ServerPlayer player, long amount) {
        if (amount <= 0) {
            return;
        }
        Profile p = DuskData.profile(player.server, player.getUUID());
        int cap = DLConfig.COMMON.levelCap.get();
        if (p.level >= cap) {
            return;
        }
        p.xp += amount;
        int gained = 0;
        boolean unlocked = false;
        while (p.level < cap && p.xp >= Progression.xpToNext(p.level)) {
            p.xp -= Progression.xpToNext(p.level);
            p.level++;
            p.points += DLConfig.COMMON.pointsPerLevel.get();
            gained++;
            if (p.level == DLConfig.COMMON.bindUnlockLevel.get()) {
                unlocked = true;
            }
        }
        if (p.level >= cap) {
            p.xp = 0;
        }
        if (gained > 0) {
            levelUp(player, p, gained, unlocked);
        }
        sync(player);
    }

    private static void levelUp(ServerPlayer player, Profile p, int gained, boolean unlocked) {
        for (com.dusklegion.ability.Ability a : com.dusklegion.ability.Ability.values()) {
            if (a.level > p.level - gained && a.level <= p.level) {
                DLNetwork.sendTo(player, new com.dusklegion.network.SystemPacket(com.dusklegion.network.SystemPacket.SKILL, a.id, "", a.level));
                player.sendSystemMessage(Component.translatable("message.dusklegion.ability_unlocked",
                        Component.translatable("ability.dusklegion." + a.id)).withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        }
        applyStats(player, p);
        Awards.level(player, p.level);
        p.umbra = p.maxUmbra();
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(), DLSounds.LEVEL_UP.get(), SoundSource.PLAYERS,
                1.0F, 1.0F);
        player.serverLevel().sendParticles(com.dusklegion.registry.DLParticles.EMBER.get(), player.getX(), player.getY() + 1.0D,
                player.getZ(), 60, 0.6D, 1.0D, 0.6D, 0.04D);
        player.serverLevel().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX(), player.getY() + 0.2D, player.getZ(), 20,
                0.5D, 0.1D, 0.5D, 0.02D);
        DLNetwork.sendTo(player, new com.dusklegion.network.SystemPacket(com.dusklegion.network.SystemPacket.LEVEL_UP,
                String.valueOf(gained * DLConfig.COMMON.pointsPerLevel.get()), com.dusklegion.data.HunterRank.letter(p.level), p.level));
        int rank = com.dusklegion.data.HunterRank.of(p.level);
        if (rank > p.hunterRank) {
            p.hunterRank = rank;
            DLNetwork.sendTo(player, new com.dusklegion.network.SystemPacket(com.dusklegion.network.SystemPacket.RANK,
                    com.dusklegion.data.HunterRank.LETTERS[rank], "", rank));
            DuskLegion.LOGGER.info("Dusk Legion: {} is now an {}-rank hunter", player.getName().getString(), com.dusklegion.data.HunterRank.LETTERS[rank]);
        }
        if (unlocked && !p.awakened) {
            p.awakened = true;
            DLNetwork.sendTo(player, new EventPacket(EventPacket.UNLOCK, p.level, 0, 0.0F, ""));
            player.sendSystemMessage(Component.translatable("message.dusklegion.unlocked").withStyle(ChatFormatting.GOLD));
        }
        if (logged++ < 10) {
            DuskLegion.LOGGER.info("Dusk Legion: {} reached level {}", player.getName().getString(), p.level);
        }
    }

    /** Spend one point on a stat. */
    public static void spend(ServerPlayer player, Stat stat) {
        Profile p = DuskData.profile(player.server, player.getUUID());
        if (p.points <= 0 || stat == null) {
            return;
        }
        p.points--;
        p.stats[stat.ordinal()]++;
        applyStats(player, p);
        sync(player);
    }

    /** Vigor and Swiftness as attribute modifiers (Might, Focus and Dominion are read where they apply). */
    public static void applyStats(ServerPlayer player, Profile p) {
        set(player.getAttribute(Attributes.MAX_HEALTH), VIGOR_ID, "dusklegion vigor", p.stat(Stat.VIGOR), AttributeModifier.Operation.ADDITION);
        set(player.getAttribute(Attributes.MOVEMENT_SPEED), SWIFT_ID, "dusklegion swiftness", p.stat(Stat.SWIFTNESS) * 0.005D,
                AttributeModifier.Operation.MULTIPLY_BASE);
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
        p.umbra = Math.min(p.umbra, p.maxUmbra());
    }

    private static void set(AttributeInstance attr, UUID id, String name, double amount, AttributeModifier.Operation op) {
        if (attr == null) {
            return;
        }
        AttributeModifier old = attr.getModifier(id);
        if (old != null && old.getAmount() == amount) {
            return;
        }
        attr.removeModifier(id);
        if (amount != 0.0D) {
            attr.addPermanentModifier(new AttributeModifier(id, name, amount, op));
        }
    }

    public static void sync(ServerPlayer player) {
        Profile p = DuskData.profile(player.server, player.getUUID());
        if (p.fillSlots()) {
            DuskData.dirty(player.server);
        }
        long now = player.server.overworld().getGameTime();
        com.dusklegion.ability.Ability[] all = com.dusklegion.ability.Ability.values();
        int[] slots = new int[com.dusklegion.ability.Ability.SLOTS];
        int[] cooling = new int[slots.length];
        for (int i = 0; i < slots.length; i++) {
            com.dusklegion.ability.Ability a = com.dusklegion.ability.Ability.byId(p.slots[i]);
            slots[i] = a == null ? -1 : a.ordinal();
            cooling[i] = a == null ? 0 : (int) Math.max(0L, p.ready.getOrDefault(a.id, 0L) - now);
        }
        int[] cooldowns = new int[all.length];
        for (int i = 0; i < all.length; i++) {
            cooldowns[i] = all[i].cooldown(p);
        }
        DLNetwork.sendTo(player, new ProfilePacket(p.level, p.xp, Progression.xpToNext(p.level), p.points, p.stats.clone(), p.umbra,
                p.maxUmbra(), Progression.umbraRegen(p), p.capacity(), p.deployedCount(), p.legion.size(), p.canBind(),
                Progression.bindPower(p), Progression.mightMultiplier(p), slots, cooling, cooldowns, p.stance, p.fieldCount(), bondMask(p)));
    }

    private static int bondMask(Profile p) {
        int m = 0;
        for (com.dusklegion.shadow.Bonds.Bond b : com.dusklegion.shadow.Bonds.Bond.values()) {
            if (p.bonds.contains(b.id)) {
                m |= 1 << b.ordinal();
            }
        }
        return m;
    }

    public static void syncLegion(ServerPlayer player) {
        Profile p = DuskData.profile(player.server, player.getUUID());
        long now = player.server.overworld().getGameTime();
        List<LegionPacket.Entry> list = new ArrayList<>();
        for (LegionRecord r : p.legion) {
            float health = r.maxHealth;
            if (r.deployed && r.entity != null) {
                Entity e = com.dusklegion.shadow.Shadows.find(player.server, r.entity);
                if (e instanceof LivingEntity le) {
                    health = le.getHealth();
                }
            } else if (r.nbt.contains("Health")) {
                health = r.nbt.getFloat("Health");
            }
            net.minecraft.nbt.CompoundTag look = new net.minecraft.nbt.CompoundTag();
            for (String key : new String[]{"HandItems", "ArmorItems", "Size", "Variant", "variant", "Type", "CollarColor", "Color",
                    "VillagerData", "IsBaby", "Age", "Saddle", "Sheared", "Pumpkin"}) {
                if (r.nbt.contains(key)) {
                    look.put(key, r.nbt.get(key).copy());
                }
            }
            if (!r.own.isEmpty()) {
                look.putBoolean("DuskLent", true);
            }
            String nature = com.dusklegion.nature.Gifts.natureOf(player.serverLevel(), r).key();
            int calling = com.dusklegion.shadow.Callings.ofRecord(r).ordinal();
            int natural = com.dusklegion.shadow.Calling.natural(r.type).ordinal();
            if (r.deployed && r.entity != null) {
                Entity live = com.dusklegion.shadow.Shadows.find(player.server, r.entity);
                if (live instanceof net.minecraft.world.entity.Mob lm) {
                    calling = com.dusklegion.shadow.Callings.of(lm).ordinal();
                    net.minecraft.nbt.CompoundTag tag = lm.getPersistentData().getCompound(com.dusklegion.shadow.Shadows.KEY);
                    natural = tag.contains("Natural") ? tag.getInt("Natural") : natural;
                }
            }
            list.add(new LegionPacket.Entry(r.id, r.type, r.name, r.kills, r.rank, r.maxHealth, health, r.power,
                    (int) Math.max(0L, r.restUntil - now), r.deployed, look, r.label(), nature, r.submerged, r.tempUntil > 0L, calling, natural,
                    r.calling >= 0));
        }
        DLNetwork.sendTo(player, new LegionPacket(list));
    }
}
