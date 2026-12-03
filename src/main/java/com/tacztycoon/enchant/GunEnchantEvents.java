package com.tacztycoon.enchant;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.compat.TaczCompat;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.economy.EconomyService;
import com.tacztycoon.economy.Money;
import com.tacztycoon.gunmod.GunParts;
import com.tacztycoon.item.TinkeredPartItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.Level;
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
import java.util.WeakHashMap;

/** Applies gun enchantments when a TaCZ bullet hits or kills, and lets anvils put gun enchantment books on guns. */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID)
public final class GunEnchantEvents {
    private static final ResourceLocation BULLET = new ResourceLocation("tacz", "bullet");
    /** TaCZ hurts twice per hit (armour-piercing part + the rest); proc-style effects run once per target per tick. */
    private static final Map<Entity, Long> LAST_PROC = new WeakHashMap<>();
    private static final Map<Entity, Long> PART_PROC = new WeakHashMap<>();
    private static final Map<Entity, Long> SPORES = new WeakHashMap<>();
    /** Manyullyn "Insatiable": shooter -> {target id, stacks, last hit tick}. */
    private static final Map<Entity, long[]> INSATIABLE = new WeakHashMap<>();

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
        return TaczCompat.isGun(gun) && (gun.isEnchanted() || GunParts.hasParts(gun)) ? gun : null;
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
        float mult = 1.0F;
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
        float amount = event.getAmount() * mult;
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
        int netherite = GunParts.level(parts, "netherite");
        if (netherite > 0) {
            target.setSecondsOnFire(2 * netherite);
            shooter.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 80, 0, true, false));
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
        int chlorophyte = GunParts.level(GunParts.levels(gun), "chlorophyte");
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
        int queens = GunParts.level(parts, "queens_slime");
        if (queens > 0) {
            shooter.heal(2.0F * queens);
            shooter.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0, true, false));
        }
        int pigIron = GunParts.level(parts, "pig_iron");
        if (pigIron > 0 && shooter instanceof Player p) {
            p.getFoodData().eat(2 * pigIron, 0.5F);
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

    /** Gun + enchanted book in an anvil. TaCZ guns are not damageable, so vanilla anvil logic would refuse them. */
    @SubscribeEvent
    public static void onAnvil(AnvilUpdateEvent event) {
        ItemStack left = event.getLeft();
        ItemStack right = event.getRight();
        if (TaczCompat.isGun(left) && right.getItem() instanceof TinkeredPartItem part) {
            if (part.material().equals(GunParts.installed(left, part.slot()))) {
                return;
            }
            ItemStack out = GunParts.install(left, part.slot(), part.material());
            int cost = 4;
            String name = event.getName();
            if (name != null && !name.isBlank() && !name.equals(left.getHoverName().getString())) {
                out.setHoverName(Component.literal(name));
                cost++;
            }
            event.setOutput(out);
            event.setCost(cost);
            event.setMaterialCost(1);
            return;
        }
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
