package com.dusklegion.shadow;

import com.dusklegion.DuskLegion;
import com.dusklegion.config.DLConfig;
import com.dusklegion.data.DuskData;
import com.dusklegion.data.Profile;
import com.dusklegion.data.Progression;
import com.dusklegion.data.Stat;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FleeSunGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RestrictSunGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * What makes a mob a shadow: a tag in its persistent data (owner, legion record, rank), and AI rebuilt on top of its
 * own so it keeps every way it had of fighting (a zombie's bite, a skeleton's bow, an armed undead's rifle) but turns
 * them on its caller's enemies.
 */
public final class Shadows {
    public static final String KEY = "dusklegion_shadow";
    private static final UUID HEALTH_ID = UUID.fromString("2e6a9d3c-1b4f-4a7e-8c5d-0f9e8d7c6b55");
    private static final UUID SPEED_ID = UUID.fromString("7d3c2b1a-0f9e-4d8c-b7a6-5e4d3c2b1a66");

    private Shadows() {
    }

    public static boolean isShadow(@Nullable Entity e) {
        return e != null && e.getPersistentData().contains(KEY);
    }

    @Nullable
    public static UUID owner(@Nullable Entity e) {
        if (!isShadow(e)) {
            return null;
        }
        CompoundTag t = e.getPersistentData().getCompound(KEY);
        return t.hasUUID("Owner") ? t.getUUID("Owner") : null;
    }

    @Nullable
    public static UUID record(Entity e) {
        CompoundTag t = e.getPersistentData().getCompound(KEY);
        return t.hasUUID("Record") ? t.getUUID("Record") : null;
    }

    public static int rank(Entity e) {
        return e.getPersistentData().getCompound(KEY).getInt("Rank");
    }

    /** A short-lived shadow called up by an art: belongs to a caller, has no record, fades at a game time. */
    public static void tagTransient(Entity e, UUID owner, long expires, int rank) {
        CompoundTag t = new CompoundTag();
        t.putUUID("Owner", owner);
        t.putLong("Expires", expires);
        t.putInt("Rank", rank);
        e.getPersistentData().put(KEY, t);
    }

    public static boolean isTransient(Entity e) {
        return isShadow(e) && e.getPersistentData().getCompound(KEY).contains("Expires");
    }

    public static long expires(Entity e) {
        return e.getPersistentData().getCompound(KEY).getLong("Expires");
    }

    public static void tag(Entity e, UUID owner, UUID record, int rank) {
        CompoundTag t = new CompoundTag();
        t.putUUID("Owner", owner);
        t.putUUID("Record", record);
        t.putInt("Rank", rank);
        e.getPersistentData().put(KEY, t);
    }

    public static void setRank(Entity e, int rank) {
        e.getPersistentData().getCompound(KEY).putInt("Rank", rank);
    }

    @Nullable
    public static ServerPlayer ownerPlayer(Entity shadow) {
        UUID o = owner(shadow);
        return o == null || shadow.getServer() == null ? null : shadow.getServer().getPlayerList().getPlayer(o);
    }

    @Nullable
    public static Entity find(MinecraftServer server, UUID id) {
        for (ServerLevel l : server.getAllLevels()) {
            Entity e = l.getEntity(id);
            if (e != null) {
                return e;
            }
        }
        return null;
    }

    /** Same side: a shadow and its caller, or two shadows of one caller. */
    public static boolean allied(Entity a, Entity b) {
        UUID oa = isShadow(a) ? owner(a) : a instanceof Player ? a.getUUID() : null;
        UUID ob = isShadow(b) ? owner(b) : b instanceof Player ? b.getUUID() : null;
        return oa != null && oa.equals(ob);
    }

    /** May this shadow fight that? Never its side, never players (unless PvP is on), never villagers, golems or pets. */
    public static boolean mayAttack(Entity shadow, @Nullable LivingEntity target) {
        if (target == null || !target.isAlive() || target == shadow || allied(shadow, target)) {
            return false;
        }
        if (target instanceof Player p) {
            return DLConfig.COMMON.shadowsHurtPlayers.get() && !p.isCreative() && !p.isSpectator();
        }
        if (target instanceof AbstractVillager || target instanceof IronGolem) {
            return false;
        }
        if (target instanceof OwnableEntity o && o.getOwnerUUID() != null) {
            return false;
        }
        if (target instanceof net.minecraft.world.entity.decoration.ArmorStand) {
            return false;
        }
        // TaCZ Tycoon's shopkeepers and arms dealers are the hunter's people, not prey
        if (!(target instanceof net.minecraft.world.entity.monster.Enemy)) {
            net.minecraft.resources.ResourceLocation id = net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(target.getType());
            if (id != null && "tacztycoon".equals(id.getNamespace())) {
                return false;
            }
        }
        return true;
    }

    /** Point a shadow at a target, for goal-driven mobs and brain-driven ones (piglins, hoglins, wardens) alike. */
    public static void setTarget(Mob mob, @Nullable LivingEntity target) {
        mob.setTarget(target);
        if (mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) {
            if (target == null) {
                mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
            } else {
                mob.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, target);
            }
        }
    }

    /** The multiplier on a shadow's health and damage: its rank and its caller's Dominion. */
    public static float multiplier(Entity shadow) {
        int dominion = 0;
        UUID o = owner(shadow);
        if (o != null && shadow.getServer() != null) {
            dominion = DuskData.profile(shadow.getServer(), o).stat(Stat.DOMINION);
        }
        return Progression.shadowMultiplier(rank(shadow), dominion);
    }

    /**
     * Rebuild a mob's AI as a shadow's: no targets of its own (it fights what threatens its caller and what its caller
     * fights), no fleeing, tempting or breeding, a follow goal, and a plain strike for creatures that never fought.
     */
    public static void adopt(Mob mob) {
        mob.targetSelector.removeAllGoals(g -> true);
        mob.targetSelector.addGoal(1, new ShadowTargetGoal(mob));
        mob.goalSelector.removeAllGoals(g -> g instanceof PanicGoal || g instanceof AvoidEntityGoal<?> || g instanceof TemptGoal
                || g instanceof BreedGoal || g instanceof FleeSunGoal || g instanceof RestrictSunGoal || griefs(g));
        if (mob instanceof PathfinderMob pm) {
            mob.goalSelector.addGoal(1, new ShadowFollowGoal(pm));
            if (ShadowGunGoal.armed(mob)) {
                mob.goalSelector.addGoal(1, new ShadowGunGoal(pm));
            }
            if (!fights(mob)) {
                mob.goalSelector.addGoal(2, new ShadowStrikeGoal(pm));
            }
        }
        mob.setPersistenceRequired();
        mob.setCanPickUpLoot(false);
        // a shadow makes no sound of its own: no groans, steps or cries to mistake for an enemy
        mob.setSilent(true);
        applyModifiers(mob);
    }

    /** Does this mob fight from range (a bow, a crossbow, a gun, fireballs)? */
    public static boolean ranged(Mob mob) {
        if (mob instanceof net.minecraft.world.entity.monster.RangedAttackMob) {
            return true;
        }
        if (String.valueOf(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(mob.getMainHandItem().getItem())).startsWith("tacz:")) {
            return true;
        }
        for (WrappedGoal w : mob.goalSelector.getAvailableGoals()) {
            String n = w.getGoal().getClass().getSimpleName();
            if (n.contains("Ranged") || n.contains("Bow") || n.contains("Crossbow") || n.contains("Gun") || n.contains("Shoot")
                    || n.contains("Fireball")) {
                return true;
            }
        }
        return false;
    }

    /** Goals that would let a shadow wreck its caller's base: breaking doors, breaching, taking blocks, raiding crops. */
    private static boolean griefs(Goal g) {
        String n = g.getClass().getName();
        return n.contains("BreakDoor") || n.contains("Breach") || n.contains("DoorBreak") || n.contains("TakeBlock")
                || n.contains("LeaveBlock") || n.contains("RaidGarden") || n.contains("MergeWithStone") || n.contains("RemoveBlock")
                || n.contains("Dig") || n.contains("EatBlock") || n.contains("EatBerries") || n.contains("Harvest");
    }

    /** Does this mob already have a way to fight (a melee, ranged, spell, swell or gun goal, or a brain that attacks)? */
    public static boolean fights(Mob mob) {
        for (WrappedGoal w : mob.goalSelector.getAvailableGoals()) {
            Goal g = w.getGoal();
            String n = g.getClass().getSimpleName();
            if (n.contains("Attack") || n.contains("Swell") || n.contains("Spell") || n.contains("Gun") || n.contains("Charge")
                    || n.contains("Shoot") || n.contains("Fireball") || n.contains("Melee")) {
                return true;
            }
        }
        return mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)
                && !mob.getBrain().checkMemory(MemoryModuleType.BREED_TARGET, MemoryStatus.REGISTERED);
    }

    /** Health scaled by rank and Dominion; a touch quicker than in life. */
    public static void applyModifiers(Mob mob) {
        float mult = multiplier(mob);
        AttributeInstance hp = mob.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) {
            AttributeModifier old = hp.getModifier(HEALTH_ID);
            double want = mult - 1.0D;
            if (old == null || Math.abs(old.getAmount() - want) > 1.0E-4D) {
                float frac = mob.getHealth() / Math.max(1.0F, mob.getMaxHealth());
                hp.removeModifier(HEALTH_ID);
                if (want > 0.0D) {
                    hp.addPermanentModifier(new AttributeModifier(HEALTH_ID, "dusklegion shadow", want, AttributeModifier.Operation.MULTIPLY_TOTAL));
                }
                mob.setHealth(Math.max(1.0F, frac * mob.getMaxHealth()));
            }
        }
        AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && speed.getModifier(SPEED_ID) == null) {
            speed.addPermanentModifier(new AttributeModifier(SPEED_ID, "dusklegion shadow", 0.1D, AttributeModifier.Operation.MULTIPLY_BASE));
        }
    }

    static void log(String fmt, Object... args) {
        DuskLegion.LOGGER.info("Dusk Legion: " + fmt, args);
    }

    public static Profile profileOf(Entity shadow) {
        UUID o = owner(shadow);
        return o == null || shadow.getServer() == null ? null : DuskData.profile(shadow.getServer(), o);
    }

    /**
     * Where a shadow would put this if its caller handed it over: the main hand for a TaCZ gun or anything that hits harder
     * than a fist, its own slot for a piece of armour; null for anything else. The same on both sides.
     */
    @javax.annotation.Nullable
    public static net.minecraft.world.entity.EquipmentSlot gearSlot(net.minecraft.world.item.ItemStack st) {
        if (st.isEmpty()) {
            return null;
        }
        if (com.dusklegion.compat.TycoonBridge.isGun(st)
                || "tacz:modern_kinetic_gun".equals(String.valueOf(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(st.getItem())))) {
            return net.minecraft.world.entity.EquipmentSlot.MAINHAND;
        }
        net.minecraft.world.entity.EquipmentSlot s = net.minecraft.world.entity.LivingEntity.getEquipmentSlotForItem(st);
        if (s.isArmor()) {
            return gearBonus(st, s, net.minecraft.world.entity.ai.attributes.Attributes.ARMOR) > 0.0D ? s : null;
        }
        return gearBonus(st, net.minecraft.world.entity.EquipmentSlot.MAINHAND, net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) > 0.0D
                ? net.minecraft.world.entity.EquipmentSlot.MAINHAND : null;
    }

    private static double gearBonus(net.minecraft.world.item.ItemStack st, net.minecraft.world.entity.EquipmentSlot slot,
                                    net.minecraft.world.entity.ai.attributes.Attribute attribute) {
        double sum = 0.0D;
        for (net.minecraft.world.entity.ai.attributes.AttributeModifier m : st.getAttributeModifiers(slot).get(attribute)) {
            if (m.getOperation() == net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION) {
                sum += m.getAmount();
            }
        }
        return sum;
    }
}
