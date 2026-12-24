package com.tacztycoon.enchant;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.compat.TaczCompat;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.economy.EconomyService;
import com.tacztycoon.economy.Money;
import com.tacztycoon.gunmod.GunParts;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.event.TickEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.WeakHashMap;

/** Applies gun enchantments when a TaCZ bullet hits or kills, and lets anvils put gun enchantment books on guns. */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID)
public final class GunEnchantEvents {
    private static final ResourceLocation BULLET = new ResourceLocation("tacz", "bullet");
    /** TaCZ hurts twice per hit (armour-piercing part + the rest); proc-style effects run once per target per tick. */
    private static final Map<Entity, Long> LAST_PROC = new WeakHashMap<>();
    private static final Map<Entity, Long> PART_PROC = new WeakHashMap<>();
    private static final Map<Entity, Long> SPORES = new WeakHashMap<>();
    /** Ender "Void Mark": target -> game time the mark runs out. */
    private static final Map<Entity, Long> VOID_MARK = new WeakHashMap<>();
    private static final Map<Entity, Long> FIRE_BURST = new WeakHashMap<>();
    /** Manyullyn "Insatiable": shooter -> {target id, stacks, last hit tick}. */
    private static final Map<Entity, long[]> INSATIABLE = new WeakHashMap<>();
    /** Brass "Clockwork": shooter -> {target id, hits, last hit tick}. */
    private static final Map<Entity, long[]> CLOCKWORK = new WeakHashMap<>();
    /** Uranium "Radioactive": target -> {stacks, last hit tick}. */
    private static final Map<Entity, long[]> RADIATION = new WeakHashMap<>();
    /** Electrum "Overcharge": shooter -> hits counted so far. */
    private static final Map<Entity, int[]> OVERCHARGE = new WeakHashMap<>();

    private GunEnchantEvents() {
    }

    public static boolean isBullet(DamageSource source) {
        Entity direct = source.getDirectEntity();
        if (direct != null && BULLET.equals(ForgeRegistries.ENTITY_TYPES.getKey(direct.getType()))) {
            return true;
        }
        return source.typeHolder().unwrapKey().map(k -> "tacz".equals(k.location().getNamespace())).orElse(false);
    }

    /** The gun that fired, if the damage is a TaCZ bullet from a living shooter holding a gun. */
    @Nullable
    private static ItemStack firedGun(DamageSource source) {
        if (!isBullet(source) || !(source.getEntity() instanceof LivingEntity shooter)) {
            return null;
        }
        ItemStack gun = shooter.getMainHandItem();
        return TaczCompat.isGun(gun) && (gun.isEnchanted() || GunParts.hasTraits(gun)) ? gun : null;
    }

    /** True the first time this is called for the target in a game tick. */
    private static boolean once(Map<Entity, Long> map, Entity target, long now) {
        Long last = map.get(target);
        if (last != null && last == now) {
            return false;
        }
        map.put(target, now);
        return true;
    }

    /** What came out of a Dusk Legion gate: its dead (tagged by the gate), its beasts and its masters; never a shadow. */
    public static boolean gateCreature(LivingEntity e) {
        if (e.getPersistentData().contains("dusklegion_shadow")) {
            return false;
        }
        if (e.getPersistentData().contains("dusklegion_dungeon")) {
            return true;
        }
        net.minecraft.resources.ResourceLocation id = net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(e.getType());
        return id != null && id.getNamespace().equals("dusklegion") && e instanceof net.minecraft.world.entity.monster.Enemy;
    }

    private static int level(ItemStack gun, Enchantment ench) {
        return gun.getEnchantmentLevel(ench);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onHurt(LivingHurtEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide) {
            return;
        }
        ItemStack gun = firedGun(event.getSource());
        if (gun == null) {
            return;
        }
        LivingEntity shooter = (LivingEntity) event.getSource().getEntity();
        float mult = 1.0F + com.tacztycoon.nightops.WeaponMastery.damageBonus(gun);
        int firepower = level(gun, GunEnchantments.FIREPOWER.get());
        mult += 0.08F * firepower;
        int executioner = level(gun, GunEnchantments.EXECUTIONER.get());
        if (executioner > 0 && target.getHealth() <= target.getMaxHealth() * 0.35F) {
            mult += 0.15F * executioner;
        }
        float distance = shooter.distanceTo(target);
        int longShot = level(gun, GunEnchantments.LONG_SHOT.get());
        if (longShot > 0) {
            mult += 0.15F * longShot * Math.max(0.0F, Math.min(1.0F, (distance - 16.0F) / 32.0F));
        }
        int gatebane = level(gun, GunEnchantments.GATEBANE.get());
        if (gatebane > 0 && gateCreature(target)) {
            mult += 0.2F * gatebane;
        }
        int pointBlank = level(gun, GunEnchantments.POINT_BLANK.get());
        if (pointBlank > 0 && distance <= 8.0F) {
            mult += 0.12F * pointBlank;
        }
        // Tinkers' part traits
        Map<String, Integer> parts = GunParts.levels(gun);
        long now = target.level().getGameTime();
        boolean firstPartThisTick = !parts.isEmpty() && once(PART_PROC, target, now);
        int cobalt = GunParts.level(parts, "cobalt");
        if (cobalt > 0) {
            mult += 0.05F * cobalt;
            shooter.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, cobalt - 1, true, false));
        }
        int manyullyn = GunParts.level(parts, "manyullyn");
        if (manyullyn > 0) {
            long[] state = INSATIABLE.get(shooter);
            int stacks = 0;
            if (state != null && state[0] == target.getId() && now - state[2] <= 60) {
                stacks = (int) state[1];
                if (firstPartThisTick) {
                    stacks = Math.min(5, stacks + 1);
                }
            }
            INSATIABLE.put(shooter, new long[]{target.getId(), stacks, now});
            mult += 0.04F * manyullyn * stacks;
        }
        int chlorophyte = GunParts.level(parts, "chlorophyte");
        if (chlorophyte > 0 && shooter.level().getBiome(shooter.blockPosition()).is(BiomeTags.IS_JUNGLE)) {
            mult += 0.10F * chlorophyte; // Jungle's Wrath: at home in the jungle
        }
        int bronze = GunParts.level(parts, "amethyst_bronze");
        if (bronze > 0 && target.getArmorValue() > 0) {
            mult += 0.08F * bronze;
        }
        // elements: conditional bonus damage
        int blaze = GunParts.level(parts, "blaze");
        if (blaze > 0 && target.isOnFire()) {
            mult += 0.06F * blaze; // Blazing: burning targets take more
        }
        int cryo = GunParts.level(parts, "cryo");
        if (cryo > 0 && target.isFullyFrozen()) {
            mult += 0.15F * cryo; // Deep Freeze: frozen solid targets shatter
        }
        int storm = GunParts.level(parts, "storm");
        if (storm > 0 && target.isInWaterRainOrBubble()) {
            mult += 0.10F * storm; // Chain Lightning: wet targets conduct
        }
        int soul = GunParts.level(parts, "soul");
        if (soul > 0 && target.isInvertedHealAndHarm()) {
            mult += 0.08F * soul; // Soul Harvest: the undead fear it
        }
        int ender = GunParts.level(parts, "ender");
        Long mark = VOID_MARK.get(target);
        if (ender > 0 && mark != null && mark > now) {
            mult += 0.10F * ender; // Void Mark
        }
        // other mods' metals
        int lead = GunParts.level(parts, "lead");
        if (lead > 0) {
            mult += 0.04F * lead; // Heavy Rounds
        }
        int silver = GunParts.level(parts, "silver");
        if (silver > 0 && target.isInvertedHealAndHarm()) {
            mult += 0.10F * silver; // Blessed
        }
        int constantan = GunParts.level(parts, "constantan");
        if (constantan > 0 && (target.isOnFire() || target.getTicksFrozen() > 0)) {
            mult += 0.08F * constantan; // Thermocouple
        }
        int darkSteel = GunParts.level(parts, "dark_steel");
        if (darkSteel > 0 && shooter.level().isNight()) {
            mult += 0.08F * darkSteel; // Nightstalker
        }
        int obsidian = GunParts.level(parts, "refined_obsidian");
        if (obsidian > 0) {
            mult += 0.05F * obsidian; // Obsidian Will
        }
        int brass = GunParts.level(parts, "brass");
        if (brass > 0) {
            // Clockwork: every 4th hit on the same target
            long[] state = CLOCKWORK.get(shooter);
            long hits = state != null && state[0] == target.getId() && now - state[2] <= 100 ? state[1] : 0;
            if (firstPartThisTick) {
                hits++;
                CLOCKWORK.put(shooter, new long[]{target.getId(), hits, now});
                if (hits % 4 == 0 && target.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.6), target.getZ(), 12, 0.3, 0.4, 0.3, 0.2);
                    sl.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.4F, 1.8F);
                }
            }
            if (hits > 0 && hits % 4 == 0) {
                mult += 0.25F * brass;
            }
        }
        float flat = 0.0F;
        int uranium = GunParts.level(parts, "uranium");
        if (uranium > 0 && firstPartThisTick) {
            // Radioactive: the 5th hit within 3 seconds bursts
            long[] r = RADIATION.get(target);
            long stacks = r != null && now - r[1] <= 60 ? r[0] + 1 : 1;
            if (stacks >= 5) {
                stacks = 0;
                flat += 4.0F * uranium;
                if (target.level() instanceof ServerLevel sl) {
                    sl.sendParticles(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.45F, 1.0F, 0.2F), 1.2F),
                            target.getX(), target.getY(0.5), target.getZ(), 30, 0.5, 0.6, 0.5, 0.0);
                    sl.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.PLAYERS, 0.8F, 1.6F);
                }
            } else if (target.level() instanceof ServerLevel sl) {
                sl.sendParticles(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.45F, 1.0F, 0.2F), 0.7F),
                        target.getX(), target.getY(0.6), target.getZ(), (int) stacks * 2, 0.3, 0.4, 0.3, 0.0);
            }
            RADIATION.put(target, new long[]{stacks, now});
        }
        int electrum = GunParts.level(parts, "electrum");
        if (electrum > 0 && firstPartThisTick) {
            // Overcharge: every 8th hit (7th at II, 6th at III, 5th at IV) calls down lightning
            int[] count = OVERCHARGE.computeIfAbsent(shooter, k -> new int[1]);
            if (++count[0] >= 9 - electrum) {
                count[0] = 0;
                flat += 2.0F + 2.0F * electrum;
                if (target.level() instanceof ServerLevel sl) {
                    LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl);
                    if (bolt != null) {
                        bolt.moveTo(target.position());
                        bolt.setVisualOnly(true);
                        sl.addFreshEntity(bolt);
                    }
                }
            }
        }
        // part quality: scrap x0.9 ... elite x1.2
        mult *= GunParts.damageMultiplier(gun);
        float amount = event.getAmount() * mult + flat;
        event.setAmount(amount);

        int hepatizon = GunParts.level(parts, "hepatizon");
        if (hepatizon > 0) {
            target.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, hepatizon - 1), shooter);
        }
        int slimesteel = GunParts.level(parts, "slimesteel");
        if (slimesteel > 0 && firstPartThisTick) {
            target.knockback(0.4F * slimesteel, shooter.getX() - target.getX(), shooter.getZ() - target.getZ());
        }
        if (chlorophyte > 0) {
            // vines snare the target...
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, chlorophyte), shooter);
            // ...and the hit bursts into poison spores (at most once a second per target)
            if (target.level() instanceof ServerLevel sl && once(SPORES, target, now / 20)) {
                double r = 1.5 + 0.5 * chlorophyte;
                sl.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, target.getX(), target.getY(0.6), target.getZ(), 25, r * 0.5, 0.5, r * 0.5, 0.01);
                sl.sendParticles(ParticleTypes.COMPOSTER, target.getX(), target.getY(0.6), target.getZ(), 12, r * 0.4, 0.4, r * 0.4, 0.0);
                for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(r))) {
                    if (e == shooter || e.isAlliedTo(shooter)
                            || (e instanceof net.minecraft.world.entity.TamableAnimal pet && pet.isOwnedBy(shooter))) {
                        continue;
                    }
                    e.addEffect(new MobEffectInstance(MobEffects.POISON, 40 + 20 * chlorophyte, chlorophyte - 1), shooter);
                }
            }
        }
        if (lead > 0) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 0), shooter);
        }
        int osmium = GunParts.level(parts, "osmium");
        if (osmium > 0 && target instanceof com.tacztycoon.entity.enemy.TycoonEnemy enemy) {
            enemy.suppress(10 * osmium); // Suppressing: the armed undead lose their aim
        }
        int desh = GunParts.level(parts, "desh");
        if (desh > 0 && firstPartThisTick) {
            target.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 10 * desh, 0), shooter);
        }
        int glowstone = GunParts.level(parts, "refined_glowstone");
        if (glowstone > 0) {
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100 * glowstone, 0), shooter);
            shooter.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, true, false));
        }
        if (firstPartThisTick && target.level() instanceof ServerLevel sl) {
            int copper = GunParts.level(parts, "copper");
            if (copper > 0) {
                // Conductive: the hit jumps to the nearest other enemy
                LivingEntity next = null;
                double best = 25.0D;
                for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(5.0D))) {
                    if (e == target || !e.isAlive() || friendly(shooter, e) || !(e instanceof Enemy)) {
                        continue;
                    }
                    double d = e.distanceToSqr(target);
                    if (d < best) {
                        best = d;
                        next = e;
                    }
                }
                if (next != null) {
                    next.hurt(shooter.damageSources().indirectMagic(shooter, shooter), amount * 0.15F * copper);
                    arc(sl, target.position().add(0, target.getBbHeight() * 0.5, 0), next.position().add(0, next.getBbHeight() * 0.5, 0));
                }
            }
            int tin = GunParts.level(parts, "tin");
            if (tin > 0) {
                // Shrapnel: splash damage around the target
                sl.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.5), target.getZ(), 10, 0.6, 0.4, 0.6, 0.3);
                for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(2.0D))) {
                    if (e != target && e.isAlive() && !friendly(shooter, e)) {
                        e.hurt(shooter.damageSources().indirectMagic(shooter, shooter), 1.0F * tin);
                    }
                }
            }
        }
        int netherite = GunParts.level(parts, "netherite");
        if (netherite > 0) {
            target.setSecondsOnFire(2 * netherite);
            shooter.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 80, 0, true, false));
        }

        if (target.level() instanceof ServerLevel sl) {
            elements(sl, shooter, target, amount, now, firstPartThisTick, blaze, cryo, storm, soul, ender);
        }

        int incendiary = level(gun, GunEnchantments.INCENDIARY.get());
        if (incendiary > 0) {
            target.setSecondsOnFire(3 * incendiary);
        }
        int frost = level(gun, GunEnchantments.FROSTBITE.get());
        if (frost > 0) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40 * frost, frost), shooter);
        }
        int toxic = level(gun, GunEnchantments.TOXIC.get());
        if (toxic > 0) {
            target.addEffect(new MobEffectInstance(MobEffects.POISON, 50 * toxic, toxic - 1), shooter);
        }
        int lifesteal = level(gun, GunEnchantments.LIFESTEAL.get());
        if (lifesteal > 0 && shooter.isAlive()) {
            shooter.heal(amount * 0.03F * lifesteal);
        }
        int thunder = level(gun, GunEnchantments.THUNDERSTRIKE.get());
        if (thunder > 0 && target.level() instanceof ServerLevel level) {
            Long last = LAST_PROC.get(target);
            if ((last == null || last != now) && level.random.nextFloat() < 0.06F * thunder) {
                LAST_PROC.put(target, now);
                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
                if (bolt != null) {
                    bolt.moveTo(target.position());
                    if (shooter instanceof ServerPlayer sp) {
                        bolt.setCause(sp);
                    }
                    level.addFreshEntity(bolt);
                }
            }
        }
    }

    private static boolean friendly(LivingEntity shooter, LivingEntity e) {
        return e == shooter || e.isAlliedTo(shooter) || com.tacztycoon.compat.DuskShadows.ownedBy(e, shooter)
                || (e instanceof net.minecraft.world.entity.TamableAnimal pet && pet.isOwnedBy(shooter))
                || (shooter instanceof Player && e instanceof Player && !TycoonConfig.COMMON.elementsHitPlayers.get());
    }

    /** Elemental part / Elemental Arms effects after the damage is set. */
    private static void elements(ServerLevel sl, LivingEntity shooter, LivingEntity target, float amount, long now, boolean first,
                                 int blaze, int cryo, int storm, int soul, int ender) {
        double x = target.getX();
        double y = target.getY(0.6);
        double z = target.getZ();
        if (blaze > 0) {
            if (!target.fireImmune()) {
                target.setSecondsOnFire(2 + 2 * blaze);
            }
            sl.sendParticles(ParticleTypes.FLAME, x, y, z, 6 + 4 * blaze, 0.25, 0.4, 0.25, 0.02);
            if (blaze >= 3 && once(FIRE_BURST, target, now / 20)) {
                // Blazing III: the hit bursts into a ring of fire
                double r = 2.0 + 0.5 * (blaze - 3);
                sl.sendParticles(ParticleTypes.LAVA, x, y, z, 8, 0.4, 0.3, 0.4, 0.0);
                sl.sendParticles(ParticleTypes.FLAME, x, target.getY() + 0.2, z, 40, r * 0.5, 0.1, r * 0.5, 0.06);
                sl.playSound(null, x, y, z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.6F, 1.2F);
                for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(r))) {
                    if (e != target && !friendly(shooter, e) && !e.fireImmune()) {
                        e.setSecondsOnFire(3);
                    }
                }
            }
        }
        if (cryo > 0) {
            if (target.canFreeze()) {
                int need = target.getTicksRequiredToFreeze();
                target.setTicksFrozen(Math.min(need + 60, target.getTicksFrozen() + 45 * cryo));
            }
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30 + 20 * cryo, cryo - 1), shooter);
            sl.sendParticles(ParticleTypes.SNOWFLAKE, x, y, z, 8 + 4 * cryo, 0.3, 0.4, 0.3, 0.02);
            if (target.isFullyFrozen()) {
                sl.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK,
                        net.minecraft.world.level.block.Blocks.PACKED_ICE.defaultBlockState()), x, y, z, 10, 0.25, 0.3, 0.25, 0.1);
            }
        }
        if (storm > 0 && first) {
            // Chain Lightning: arcs to nearby hostile mobs
            double r = 3.0 + 1.5 * storm;
            int arcs = 1 + storm;
            float arcDamage = amount * (0.2F + 0.1F * storm);
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 10, 0.3, 0.4, 0.3, 0.2);
            List<LivingEntity> near = sl.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(r),
                    e -> e != target && e.isAlive() && e instanceof Enemy && !friendly(shooter, e));
            near.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(target)));
            for (int i = 0; i < Math.min(arcs, near.size()); i++) {
                LivingEntity e = near.get(i);
                arc(sl, target.position().add(0, target.getBbHeight() * 0.6, 0), e.position().add(0, e.getBbHeight() * 0.6, 0));
                e.hurt(sl.damageSources().indirectMagic(shooter, shooter), arcDamage);
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 3), shooter);
            }
            if (!near.isEmpty()) {
                sl.playSound(null, x, y, z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.35F, 1.9F);
            }
        }
        if (soul > 0) {
            if (!target.isInvertedHealAndHarm()) {
                target.addEffect(new MobEffectInstance(MobEffects.WITHER, 40 + 20 * soul, soul >= 3 ? 1 : 0), shooter);
            }
            if (shooter.isAlive()) {
                shooter.heal(amount * 0.05F * soul);
            }
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y, z, 4 + 3 * soul, 0.25, 0.4, 0.25, 0.02);
            sl.sendParticles(ParticleTypes.SOUL, x, y, z, 1 + soul, 0.2, 0.3, 0.2, 0.03);
        }
        if (ender > 0 && first) {
            sl.sendParticles(ParticleTypes.PORTAL, x, y, z, 12 + 6 * ender, 0.3, 0.5, 0.3, 0.4);
            boolean boss = target.getType().is(Tags.EntityTypes.BOSSES);
            if (!boss && sl.random.nextFloat() < 0.08F * ender) {
                // Warp: the target is flung somewhere nearby and marked
                for (int i = 0; i < 16; i++) {
                    double tx = target.getX() + (sl.random.nextDouble() - 0.5) * 16.0;
                    double ty = Mth.clamp(target.getY() + (sl.random.nextInt(16) - 8), sl.getMinBuildHeight(), sl.getMaxBuildHeight() - 1);
                    double tz = target.getZ() + (sl.random.nextDouble() - 0.5) * 16.0;
                    if (target.randomTeleport(tx, ty, tz, true)) {
                        sl.playSound(null, x, y, z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8F, 1.0F);
                        sl.sendParticles(ParticleTypes.REVERSE_PORTAL, target.getX(), target.getY(0.5), target.getZ(), 30, 0.3, 0.6, 0.3, 0.05);
                        break;
                    }
                }
                VOID_MARK.put(target, now + 80);
                target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80, 0), shooter);
            }
        }
    }

    /** A crackling line of sparks between two points. */
    private static void arc(ServerLevel sl, Vec3 from, Vec3 to) {
        Vec3 d = to.subtract(from);
        int steps = Math.max(3, (int) (d.length() * 3));
        for (int i = 0; i <= steps; i++) {
            Vec3 p = from.add(d.scale(i / (double) steps));
            double j = i == 0 || i == steps ? 0 : 0.15;
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x + (sl.random.nextDouble() - 0.5) * j, p.y + (sl.random.nextDouble() - 0.5) * j,
                    p.z + (sl.random.nextDouble() - 0.5) * j, 1, 0, 0, 0, 0);
        }
    }

    /** Chlorophyte "Photosynthesis": holding a chlorophyte-part gun in open daylight slowly heals you. */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        Player player = event.player;
        if (event.phase != TickEvent.Phase.END || player.level().isClientSide || player.tickCount % 80 != 0) {
            return;
        }
        ItemStack gun = player.getMainHandItem();
        if (!TaczCompat.isGun(gun) || !GunParts.hasParts(gun)) {
            return;
        }
        Map<String, Integer> held = GunParts.levels(gun);
        int aluminum = GunParts.level(held, "aluminum");
        if (aluminum > 0) {
            player.addEffect(new MobEffectInstance(MobEffects.JUMP, 100, aluminum - 1, true, false)); // Featherweight
        }
        int chlorophyte = GunParts.level(held, "chlorophyte");
        Level level = player.level();
        if (chlorophyte > 0 && level.isDay() && !level.isRainingAt(player.blockPosition())
                && level.canSeeSky(player.blockPosition().above()) && player.getHealth() < player.getMaxHealth()) {
            player.heal(chlorophyte);
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide) {
            return;
        }
        ItemStack gun = firedGun(event.getSource());
        if (gun == null || !(event.getSource().getEntity() instanceof LivingEntity shooter)) {
            return;
        }
        Map<String, Integer> parts = GunParts.levels(gun);
        int soulKill = GunParts.level(parts, "soul");
        if (soulKill > 0 && shooter.isAlive()) {
            // Soul Harvest: kills give a shield of absorption hearts
            MobEffectInstance cur = shooter.getEffect(MobEffects.ABSORPTION);
            int amp = Math.min(soulKill - 1, cur == null ? 0 : cur.getAmplifier() + 1);
            shooter.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, amp, false, true));
            if (target.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.SOUL, target.getX(), target.getY(0.5), target.getZ(), 6 + 2 * soulKill, 0.3, 0.4, 0.3, 0.05);
            }
        }
        int queens = GunParts.level(parts, "queens_slime");
        if (queens > 0) {
            shooter.heal(2.0F * queens);
            shooter.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0, true, false));
        }
        int pigIron = GunParts.level(parts, "pig_iron");
        if (pigIron > 0 && shooter instanceof Player p) {
            p.getFoodData().eat(2 * pigIron, 0.5F);
        }
        int bronzeKill = GunParts.level(parts, "bronze");
        if (bronzeKill > 0) {
            shooter.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40 * bronzeKill, 0, true, true)); // Bulwark
        }
        int energetic = GunParts.level(parts, "energetic_alloy");
        if (energetic > 0) {
            shooter.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60 * energetic, 1, true, true)); // Adrenaline
            shooter.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 60 * energetic, 1, true, true));
        }
        if (!(shooter instanceof ServerPlayer player)) {
            return;
        }
        int roseGold = GunParts.level(parts, "rose_gold");
        if (roseGold > 0 && target instanceof Enemy) {
            long paid = EconomyService.payForGoods(player.server, player.getUUID(), Money.toCents(1.0D * roseGold), 1.0D);
            if (paid > 0) {
                EconomyService.sync(player);
            }
        }
        int scavenger = level(gun, GunEnchantments.SCAVENGER.get());
        if (scavenger > 0 && player.getRandom().nextFloat() < Math.min(0.75F, 0.25F * scavenger)) {
            ResourceLocation gunId = TaczCompat.gunId(gun);
            ResourceLocation ammo = gunId == null ? null : TaczCompat.ammoOf(gunId);
            var ammoItem = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tacz", "ammo"));
            if (ammo != null && ammoItem != null && ammoItem != Items.AIR) {
                ItemStack rounds = new ItemStack(ammoItem, 1 + player.getRandom().nextInt(3 * scavenger));
                rounds.getOrCreateTag().putString("AmmoId", ammo.toString());
                if (!player.getInventory().add(rounds)) {
                    player.drop(rounds, false);
                }
            }
        }
        int bounty = level(gun, GunEnchantments.BOUNTY_HUNTER.get());
        if (bounty > 0 && target instanceof Enemy && !(target instanceof Player)) {
            double dollars = TycoonConfig.COMMON.bountyPerKill.get() * bounty;
            if (target.getType().is(Tags.EntityTypes.BOSSES)) {
                dollars *= 20.0D;
            }
            long paid = EconomyService.payForGoods(player.server, player.getUUID(), Money.toCents(dollars), 1.0D);
            if (paid > 0) {
                player.displayClientMessage(Component.translatable("message.tacztycoon.bounty", Money.format(paid))
                        .withStyle(ChatFormatting.GOLD), true);
                EconomyService.sync(player);
            }
        }
    }

    /** Zinc "Galvanized" and Refined Obsidian "Obsidian Will": the gun in your hand protects you. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHolderHurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof Player holder) || holder.level().isClientSide) {
            return;
        }
        ItemStack held = holder.getMainHandItem();
        if (!TaczCompat.isGun(held) || !GunParts.hasParts(held)) {
            return;
        }
        Map<String, Integer> parts = GunParts.levels(held);
        float factor = 1.0F;
        int zinc = GunParts.level(parts, "zinc");
        if (zinc > 0 && (isBullet(event.getSource()) || event.getSource().is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE))) {
            factor -= 0.06F * zinc;
        }
        int obsidian = GunParts.level(parts, "refined_obsidian");
        if (obsidian > 0) {
            factor -= 0.04F * obsidian;
        }
        if (factor < 1.0F) {
            event.setAmount(event.getAmount() * Math.max(0.5F, factor));
        }
    }

    /** Nickel "Magnetic": drops from your kills land at your feet... */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDrops(net.minecraftforge.event.entity.living.LivingDropsEvent event) {
        ItemStack gun = firedGun(event.getSource());
        if (gun == null || !(event.getSource().getEntity() instanceof LivingEntity shooter)
                || GunParts.level(GunParts.levels(gun), "nickel") <= 0 || shooter.level() != event.getEntity().level()) {
            return;
        }
        for (net.minecraft.world.entity.item.ItemEntity drop : event.getDrops()) {
            drop.setPos(shooter.getX(), shooter.getY() + 0.25D, shooter.getZ());
            drop.setDeltaMovement(Vec3.ZERO);
            drop.setNoPickUpDelay();
        }
    }

    /** ...and their experience goes straight to you. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onXp(net.minecraftforge.event.entity.living.LivingExperienceDropEvent event) {
        Player player = event.getAttackingPlayer();
        DamageSource last = event.getEntity().getLastDamageSource();
        if (player == null || last == null || player.level().isClientSide || event.getDroppedExperience() <= 0) {
            return;
        }
        ItemStack gun = firedGun(last);
        if (gun != null && last.getEntity() == player && GunParts.level(GunParts.levels(gun), "nickel") > 0) {
            player.giveExperiencePoints(event.getDroppedExperience());
            event.setDroppedExperience(0);
        }
    }

    /** Gun + enchanted book in an anvil. TaCZ guns are not damageable, so vanilla anvil logic would refuse them. */
    @SubscribeEvent
    public static void onAnvil(AnvilUpdateEvent event) {
        ItemStack left = event.getLeft();
        ItemStack right = event.getRight();
        if (!TaczCompat.isGun(left) || !right.is(Items.ENCHANTED_BOOK)) {
            return;
        }
        Map<Enchantment, Integer> current = new LinkedHashMap<>(EnchantmentHelper.getEnchantments(left));
        Map<Enchantment, Integer> book = EnchantmentHelper.getEnchantments(right);
        boolean changed = false;
        int cost = 0;
        for (Map.Entry<Enchantment, Integer> e : book.entrySet()) {
            Enchantment ench = e.getKey();
            if (!ench.canEnchant(left)) {
                continue;
            }
            boolean compatible = true;
            for (Enchantment other : current.keySet()) {
                if (other != ench && !ench.isCompatibleWith(other)) {
                    compatible = false;
                    break;
                }
            }
            if (!compatible) {
                cost++;
                continue;
            }
            int have = current.getOrDefault(ench, 0);
            int add = e.getValue();
            int level = have == add ? add + 1 : Math.max(have, add);
            level = Math.min(level, ench.getMaxLevel());
            if (level <= have) {
                continue;
            }
            current.put(ench, level);
            changed = true;
            int weight = switch (ench.getRarity()) {
                case COMMON -> 1;
                case UNCOMMON -> 1;
                case RARE -> 2;
                case VERY_RARE -> 4;
            };
            cost += weight * level;
        }
        if (!changed) {
            return;
        }
        ItemStack out = left.copy();
        EnchantmentHelper.setEnchantments(current, out);
        String name = event.getName();
        if (name != null && !name.isBlank() && !name.equals(left.getHoverName().getString())) {
            out.setHoverName(Component.literal(name));
            cost++;
        }
        event.setOutput(out);
        event.setCost(Math.max(1, cost));
        event.setMaterialCost(1);
    }
}
