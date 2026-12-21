package com.dusklegion.nature;

import com.dusklegion.DuskLegion;
import com.dusklegion.data.DuskData;
import com.dusklegion.data.LegionRecord;
import com.dusklegion.data.Profile;
import com.dusklegion.registry.DLParticles;
import com.dusklegion.shadow.Legion;
import com.dusklegion.shadow.Mounts;
import com.dusklegion.shadow.Shadows;
import com.dusklegion.shadow.Whispers;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.PlayerEnderChestContainer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Gifts: what a shadow does for its caller outside the fight. Passive gifts work while the shadow is in the field and
 * with its caller (sunk in their shadow, or out within 48 blocks); each kind counts once however many shadows carry it.
 * Active gifts are used by touching the shadow (right-click), or from the Legion screen.
 */
public final class Gifts {
    private static final UUID STEADY_ID = UUID.fromString("5b0e3c1d-9a2f-4e6b-8c7d-1f2e3d4c5b6a");
    /** Per caller: the gift ids at work right now (for the event hooks). */
    private static final Map<UUID, Set<String>> ACTIVE = new HashMap<>();
    /** Per caller: gift parameters by id (the largest radius wins). */
    private static final Map<UUID, Map<String, Part>> PARTS = new HashMap<>();
    private static final Map<UUID, Vec3> LAST_POS = new HashMap<>();
    private static final Map<UUID, Map<Integer, Long>> SEEN = new HashMap<>();
    /** Creature type -> nature key, for types the table does not name (worked out once from a probe). */
    private static final Map<String, String> PROBED = new HashMap<>();
    private static int logged;

    private Gifts() {
    }

    public static boolean has(LivingEntity player, String gift) {
        Set<String> s = ACTIVE.get(player.getUUID());
        return s != null && s.contains(gift);
    }

    /** A record's nature (classifying its creature once, if the table does not name it). */
    public static Nature natureOf(ServerLevel level, LegionRecord r) {
        if (r.entity != null) {
            Entity e = level.getServer() == null ? null : Shadows.find(level.getServer(), r.entity);
            if (e != null) {
                return Natures.of(e);
            }
        }
        Nature n = Natures.byKey(r.type);
        if (n != null) {
            return n;
        }
        String known = PROBED.get(r.type);
        if (known != null && Natures.byKey(known) != null) {
            return Natures.byKey(known);
        }
        EntityType<?> type = EntityType.byString(r.type).orElse(null);
        Entity probe = type == null ? null : type.create(level);
        if (probe == null) {
            return Natures.byKey("archetype:fiend") != null ? Natures.byKey("archetype:fiend")
                    : new Nature("archetype:fiend", "stalk", Part.NONE, Part.NONE);
        }
        try {
            probe.load(r.nbt.copy());
        } catch (RuntimeException ignored) {
        }
        Nature out = Natures.of(probe);
        probe.discard();
        PROBED.put(r.type, out.key());
        return out;
    }

    // --------------------------------------------------------------------------------------------- passive gifts

    /** Every second, per caller. */
    public static void tick(ServerPlayer player) {
        Profile p = DuskData.profile(player.server, player.getUUID());
        long now = player.server.overworld().getGameTime();
        ServerLevel level = player.serverLevel();
        Set<String> active = new HashSet<>();
        Map<String, Part> parts = new HashMap<>();
        Map<String, LegionRecord> carriers = new HashMap<>();
        List<String[]> auras = new ArrayList<>();
        for (LegionRecord r : p.legion) {
            if (!r.deployed || r.restUntil > now) {
                continue;
            }
            Mob out = null;
            if (r.entity != null) {
                Entity e = Shadows.find(player.server, r.entity);
                if (!(e instanceof Mob m) || m.level() != player.level() || m.distanceTo(player) > 48.0D) {
                    continue;
                }
                out = m;
            } else if (!r.submerged) {
                continue;
            }
            Nature n = out != null ? Natures.of(out) : natureOf(level, r);
            Part g = n.gift();
            if (g.id().isEmpty()) {
                continue;
            }
            active.add(g.id());
            Part had = parts.get(g.id());
            if (had == null || g.d("r", 0) > had.d("r", 0)) {
                parts.put(g.id(), g);
            }
            carriers.putIfAbsent(g.id(), r);
            if (g.is("trickle")) {
                trickle(player, r, g, now);
            } else if (g.is("aura")) {
                for (JsonElement e : g.list("effects")) {
                    JsonArray a = e.getAsJsonArray();
                    auras.add(new String[]{a.get(0).getAsString(), String.valueOf(a.get(1).getAsInt())});
                }
            } else if (g.is("immune")) {
                for (JsonElement e : g.list("effects")) {
                    MobEffect eff = effect(e.getAsString());
                    if (eff != null) {
                        player.removeEffect(eff);
                    }
                }
                if (g.b("cold")) {
                    active.add("cold");
                }
                if (g.b("fire")) {
                    active.add("fire");
                }
            }
        }
        ACTIVE.put(player.getUUID(), active);
        PARTS.put(player.getUUID(), parts);
        // auras: the strongest of each effect
        Map<String, Integer> best = new HashMap<>();
        for (String[] a : auras) {
            best.merge(a[0], Integer.parseInt(a[1]), Math::max);
        }
        for (Map.Entry<String, Integer> e : best.entrySet()) {
            MobEffect eff = effect(e.getKey());
            if (eff == null) {
                continue;
            }
            if (eff == MobEffects.SLOW_FALLING && !(player.fallDistance > 2.0F && !player.onGround())) {
                continue;
            }
            keep(player, eff, e.getValue(), eff == MobEffects.NIGHT_VISION ? 260 : 60);
        }
        if (active.contains("cold") || active.contains("snow") || active.contains("polar")) {
            if (player.getTicksFrozen() > 0) {
                player.setTicksFrozen(0);
            }
        }
        if (active.contains("fire")) {
            keep(player, MobEffects.FIRE_RESISTANCE, 0, 60);
        }
        steady(player, active.contains("steady"));
        for (String id : active) {
            try {
                passive(player, id, parts.get(id), carriers.get(id), now, level, p);
            } catch (RuntimeException ex) {
                if (logged++ < 10) {
                    DuskLegion.LOGGER.warn("Dusk Legion: a shadow's gift {} failed: {}", id, ex.toString());
                }
            }
        }
        LAST_POS.put(player.getUUID(), player.position());
        long day = level.getDayTime() % 24000L;
        if (day >= 13000L && day < 13040L && !p.legion.isEmpty()) {
            for (LegionRecord r : p.legion) {
                if (r.deployed) {
                    Whispers.say(player, "night", r.label());
                    break;
                }
            }
        }
    }

    private static void passive(ServerPlayer player, String id, @Nullable Part g, @Nullable LegionRecord r, long now, ServerLevel level, Profile p) {
        if (g == null || r == null) {
            return;
        }
        switch (id) {
            case "hen" -> {
                if (player.fallDistance > 2.0F && !player.onGround()) {
                    keep(player, MobEffects.SLOW_FALLING, 0, 40);
                }
                trickle(player, r, item("minecraft:egg", 300, 16), now);
            }
            case "insomnia" -> {
                if (player.fallDistance > 2.0F && !player.onGround()) {
                    keep(player, MobEffects.SLOW_FALLING, 0, 40);
                }
                if (now % 400L < 20L) {
                    player.resetStat(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));
                }
            }
            case "goat" -> keep(player, MobEffects.JUMP, 0, 60);
            case "snow" -> trickle(player, r, item("minecraft:snowball", 60, 16), now);
            case "polar" -> {
                if (due(r, now, 240)) {
                    give(player, new ItemStack(player.getRandom().nextBoolean() ? Items.COD : Items.SALMON));
                }
            }
            case "deep" -> {
                player.removeEffect(MobEffects.DARKNESS);
                player.removeEffect(MobEffects.BLINDNESS);
                sense(player, r, g.d("r", 24), now, true);
            }
            case "sense" -> {
                if (g.b("night")) {
                    keep(player, MobEffects.NIGHT_VISION, 0, 260);
                }
                sense(player, r, g.d("r", 16), now, true);
            }
            case "lookout" -> lookout(player, r, now);
            case "ward" -> {
                for (Creeper c : level.getEntitiesOfClass(Creeper.class, player.getBoundingBox().inflate(12.0D))) {
                    if (!Shadows.isShadow(c) && c.getSwellDir() > 0) {
                        c.setSwellDir(-1);
                    }
                }
                long dayIdx = level.getDayTime() / 24000L;
                long dayTime = level.getDayTime() % 24000L;
                if (dayTime < 2000L && p.giftTimes.getOrDefault("ward_day", -1L) != dayIdx) {
                    p.giftTimes.put("ward_day", dayIdx);
                    loot(player, BuiltInLootTables.CAT_MORNING_GIFT, LootContextParamSets.GIFT);
                    Whispers.say(player, "present", r.label());
                }
            }
            case "fed" -> {
                net.minecraft.world.food.FoodData f = player.getFoodData();
                f.setExhaustion(Math.max(0.0F, f.getExhaustionLevel() - 0.3F));
            }
            case "hero" -> {
                if (!level.getEntitiesOfClass(AbstractVillager.class, player.getBoundingBox().inflate(32.0D)).isEmpty()) {
                    keep(player, MobEffects.HERO_OF_THE_VILLAGE, 0, 60);
                }
            }
            case "bulwark" -> keep(player, MobEffects.DAMAGE_RESISTANCE, g.i("amp", 0), 60);
            case "withering", "dread" -> {
                double rr = g.d("r", 8);
                for (Mob m : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(rr))) {
                    if (m instanceof Enemy && !Shadows.isShadow(m) && m.distanceTo(player) <= rr) {
                        if (id.equals("withering")) {
                            m.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0));
                        } else {
                            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0));
                            m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0));
                        }
                    }
                }
            }
            case "lazy" -> {
                Vec3 last = LAST_POS.get(player.getUUID());
                if (last != null && last.distanceToSqr(player.position()) < 0.01D && player.getHealth() < player.getMaxHealth()) {
                    keep(player, MobEffects.REGENERATION, 0, 50);
                }
            }
            case "sun" -> {
                if (level.isDay() && level.canSeeSky(player.blockPosition().above())) {
                    keep(player, MobEffects.REGENERATION, 0, 60);
                }
            }
            case "grow" -> {
                if (now % 400L < 20L) {
                    grow(player, level);
                }
            }
            case "fetch" -> fetch(player, level, g.d("r", 16));
            case "forage" -> {
                if (due(r, now, 240 + player.getRandom().nextInt(120))) {
                    forage(player, g.s("table", "critter"));
                    Whispers.say(player, "found", r.label());
                }
            }
            case "seeds" -> {
                if (due(r, now, 600)) {
                    give(player, new ItemStack(player.getRandom().nextBoolean() ? Items.TORCHFLOWER_SEEDS : Items.PITCHER_POD));
                    Whispers.say(player, "found", r.label());
                }
            }
            case "scavenge" -> {
                if (due(r, now, g.i("every", 120))) {
                    scavenge(player, g.i("n", 1));
                }
            }
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------------------------- hooks (ShadowEvents)

    /** The caller was hurt: spines, a war cry, ghast tears. */
    public static void onOwnerHurt(ServerPlayer player, net.minecraft.world.damagesource.DamageSource src, float amount) {
        Profile p = DuskData.profile(player.server, player.getUUID());
        long now = player.server.overworld().getGameTime();
        Entity attacker = src.getEntity();
        if (has(player, "thorns") && attacker instanceof LivingEntity le && src.getDirectEntity() == attacker && le.distanceTo(player) < 4.0D
                && !Shadows.allied(player, le)) {
            le.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
            player.serverLevel().sendParticles(ParticleTypes.CRIT, le.getX(), le.getY() + le.getBbHeight() * 0.5, le.getZ(), 8, 0.3, 0.3, 0.3, 0.1);
        }
        if (has(player, "wrath") && now - p.giftTimes.getOrDefault("wrath", -100000L) > 600L) {
            p.giftTimes.put("wrath", now);
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 120, 1, false, true));
        }
        if (has(player, "regen") && player.getHealth() - amount < player.getMaxHealth() * 0.4F
                && now - p.giftTimes.getOrDefault("regen", -100000L) > 1200L) {
            p.giftTimes.put("regen", now);
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 1, false, true));
        }
    }

    /** The caller would die: the evoker's bargain takes the blow (once every twenty minutes). True if it did. */
    public static boolean saveFromDeath(ServerPlayer player) {
        if (!has(player, "totem")) {
            return false;
        }
        Profile p = DuskData.profile(player.server, player.getUUID());
        long now = player.server.overworld().getGameTime();
        if (now - p.giftTimes.getOrDefault("totem", -1000000L) < 24000L) {
            return false;
        }
        p.giftTimes.put("totem", now);
        player.setHealth(4.0F);
        player.removeAllEffects();
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 900, 1));
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 1));
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 800, 0));
        player.level().broadcastEntityEvent(player, (byte) 35);
        player.displayClientMessage(Component.translatable("message.dusklegion.totem").withStyle(ChatFormatting.GOLD), true);
        DuskData.dirty(player.server);
        DuskLegion.LOGGER.info("Dusk Legion: a shadow took a killing blow for {}", player.getScoreboardName());
        return true;
    }

    /** The caller made a kill. */
    public static void onOwnerKill(ServerPlayer player) {
        if (has(player, "feast")) {
            player.heal(2.0F);
        }
    }

    /** Should this mob be kept from setting its sights on the caller? (the dead's kinship, stealth, cats, piglins, endermen) */
    public static boolean veils(Mob m, ServerPlayer player) {
        double d = m.distanceTo(player);
        boolean provoked = m.getLastHurtByMob() == player && m.tickCount - m.getLastHurtByMobTimestamp() < 600;
        if (provoked) {
            return false;
        }
        if (has(player, "scent") && player.isShiftKeyDown() && m.getMobType() == MobType.UNDEAD
                && d > (com.dusklegion.config.DLConfig.COMMON.undeadScent.get() ? 8.0D : 16.0D)) {
            return true;
        }
        if (has(player, "stealth") && player.isShiftKeyDown() && m instanceof Enemy && d > 6.0D) {
            return true;
        }
        if (has(player, "ward") && (m instanceof Creeper || m instanceof Phantom)) {
            return true;
        }
        if (has(player, "barter") && (m instanceof AbstractPiglin || m instanceof Hoglin)) {
            return true;
        }
        return has(player, "ender") && m instanceof EnderMan;
    }

    public static boolean noFallDamage(ServerPlayer player) {
        return has(player, "bouncy") || player.getVehicle() != null && Shadows.isShadow(player.getVehicle()) && Shadows.allied(player.getVehicle(), player);
    }

    // ---------------------------------------------------------------------------------------------- active gifts

    /** Touching one's own shadow. PASS lets the game handle it (a villager's trades). */
    public static net.minecraft.world.InteractionResult touch(ServerPlayer player, Mob mob, InteractionHand hand) {
        LegionRecord r = Legion.recordOf(mob);
        if (r == null) {
            return net.minecraft.world.InteractionResult.PASS;
        }
        Part g = Natures.of(mob).gift();
        if (g.is("trade")) {
            return net.minecraft.world.InteractionResult.PASS;
        }
        use(player, r, mob, g, hand);
        return net.minecraft.world.InteractionResult.SUCCESS;
    }

    /** The Legion screen's gift button. */
    public static void useFromScreen(ServerPlayer player, LegionRecord r) {
        Part g = natureOf(player.serverLevel(), r).gift();
        Mob mob = null;
        if (r.entity != null && Shadows.find(player.server, r.entity) instanceof Mob m) {
            mob = m;
        }
        if (g.is("trade") || g.is("mount") || g.is("shear") || g.is("milk") || g.is("stew") || g.is("goat") || g.is("barter")) {
            if (mob == null) {
                mob = Legion.callUp(player, r);
            }
            if (mob == null) {
                return;
            }
            if (g.is("trade")) {
                player.displayClientMessage(Component.translatable("message.dusklegion.gift_trade", r.label()), true);
                return;
            }
        }
        use(player, r, mob, g, InteractionHand.MAIN_HAND);
    }

    private static void use(ServerPlayer player, LegionRecord r, @Nullable Mob mob, Part g, InteractionHand hand) {
        long now = player.server.overworld().getGameTime();
        ItemStack held = player.getItemInHand(hand);
        String name = r.label();
        switch (g.id()) {
            case "milk", "goat", "stew" -> {
                if (g.is("stew") ? held.is(Items.BOWL) : held.is(Items.BUCKET)) {
                    ItemStack out = new ItemStack(g.is("stew") ? Items.MUSHROOM_STEW : Items.MILK_BUCKET);
                    held.shrink(1);
                    give(player, out);
                    return;
                }
                if (now < r.giftReady) {
                    wait(player, name, r.giftReady - now);
                    return;
                }
                int n = 0;
                for (MobEffectInstance e : new ArrayList<>(player.getActiveEffects())) {
                    if (e.getEffect().getCategory() == MobEffectCategory.HARMFUL) {
                        player.removeEffect(e.getEffect());
                        n++;
                    }
                }
                r.giftReady = now + 600L;
                player.displayClientMessage(Component.translatable("message.dusklegion.gift_cleansed", name, n), true);
            }
            case "shear" -> {
                if (now < r.giftReady) {
                    wait(player, name, r.giftReady - now);
                    return;
                }
                DyeColor c = DyeColor.byId(r.nbt.getByte("Color"));
                Item wool = ForgeRegistries.ITEMS.getValue(new ResourceLocation("minecraft", c.getName() + "_wool"));
                give(player, new ItemStack(wool == null ? Items.WHITE_WOOL : wool, 2 + player.getRandom().nextInt(2)));
                r.giftReady = now + 6000L;
            }
            case "pack" -> openPack(player, r);
            case "ender" -> {
                PlayerEnderChestContainer ec = player.getEnderChestInventory();
                ec.setActiveChest(null);
                player.openMenu(new SimpleMenuProvider((id, inv, pl) -> ChestMenu.threeRows(id, inv, ec), Component.translatable("container.enderchest")));
            }
            case "barter" -> {
                if (!held.is(Items.GOLD_INGOT)) {
                    player.displayClientMessage(Component.translatable("message.dusklegion.gift_barter", name), true);
                    return;
                }
                held.shrink(1);
                loot(player, BuiltInLootTables.PIGLIN_BARTERING, LootContextParamSets.PIGLIN_BARTER);
            }
            case "brew" -> {
                if (now < r.giftReady) {
                    wait(player, name, r.giftReady - now);
                    return;
                }
                Potion[] good = {Potions.STRONG_HEALING, Potions.LONG_REGENERATION, Potions.LONG_SWIFTNESS, Potions.LONG_FIRE_RESISTANCE,
                        Potions.LONG_NIGHT_VISION, Potions.LONG_WATER_BREATHING, Potions.STRONG_STRENGTH, Potions.LONG_SLOW_FALLING};
                give(player, PotionUtils.setPotion(new ItemStack(Items.POTION), good[player.getRandom().nextInt(good.length)]));
                r.giftReady = now + 6000L;
            }
            case "smelt" -> {
                if (held.isEmpty()) {
                    player.displayClientMessage(Component.translatable("message.dusklegion.gift_smelt", name), true);
                    return;
                }
                Optional<SmeltingRecipe> recipe = player.level().getRecipeManager().getRecipeFor(RecipeType.SMELTING,
                        new SimpleContainer(one(held)), player.level());
                if (recipe.isEmpty()) {
                    player.displayClientMessage(Component.translatable("message.dusklegion.gift_smelt_no", name), true);
                    return;
                }
                ItemStack result = recipe.get().getResultItem(player.level().registryAccess()).copy();
                int count = held.getCount();
                held.shrink(count);
                result.setCount(Math.min(result.getMaxStackSize() * 4, result.getCount() * count));
                while (!result.isEmpty()) {
                    give(player, result.split(result.getMaxStackSize()));
                }
                player.giveExperiencePoints(Math.max(1, Math.round(recipe.get().getExperience() * count)));
                if (mob != null) {
                    ((ServerLevel) mob.level()).sendParticles(ParticleTypes.FLAME, mob.getX(), mob.getY() + mob.getBbHeight() * 0.5, mob.getZ(), 20,
                            0.3, 0.4, 0.3, 0.02);
                }
            }
            case "mount" -> {
                if (mob == null) {
                    mob = Legion.callUp(player, r);
                }
                if (mob != null) {
                    r.heldUntil = now + 72000L;
                    Mounts.mount(mob, player);
                }
            }
            case "veil" -> {
                if (now < r.giftReady) {
                    wait(player, name, r.giftReady - now);
                    return;
                }
                player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 600, 0, false, false, true));
                r.giftReady = now + 2400L;
                player.serverLevel().sendParticles(ParticleTypes.SQUID_INK, player.getX(), player.getY() + 1.0D, player.getZ(), 30, 0.4, 0.6, 0.4, 0.05);
            }
            default -> player.displayClientMessage(Component.translatable("message.dusklegion.gift_passive", name,
                    Component.translatable(natureOf(player.serverLevel(), r).lang() + ".gift")), true);
        }
        DuskData.dirty(player.server);
    }

    private static ItemStack one(ItemStack st) {
        ItemStack c = st.copy();
        c.setCount(1);
        return c;
    }

    private static void wait(ServerPlayer player, String name, long ticks) {
        player.displayClientMessage(Component.translatable("message.dusklegion.gift_wait", name, (ticks + 19) / 20), true);
    }

    /** Its pack: 27 slots kept in its record, wherever it is. */
    private static void openPack(ServerPlayer player, LegionRecord r) {
        SimpleContainer box = new SimpleContainer(27) {
            @Override
            public void setChanged() {
                super.setChanged();
                ListTag list = new ListTag();
                for (int i = 0; i < getContainerSize(); i++) {
                    ItemStack st = getItem(i);
                    if (!st.isEmpty()) {
                        CompoundTag t = st.save(new CompoundTag());
                        t.putByte("Slot", (byte) i);
                        list.add(t);
                    }
                }
                r.pack = list;
                DuskData.dirty(player.server);
            }
        };
        for (net.minecraft.nbt.Tag t : r.pack) {
            CompoundTag c = (CompoundTag) t;
            int slot = c.getByte("Slot") & 255;
            if (slot < 27) {
                box.setItem(slot, ItemStack.of(c));
            }
        }
        player.openMenu(new SimpleMenuProvider((id, inv, pl) -> ChestMenu.threeRows(id, inv, box),
                Component.translatable("container.dusklegion.pack", r.label())));
    }

    // -------------------------------------------------------------------------------------------------- helpers

    private static void keep(ServerPlayer player, MobEffect e, int amp, int ticks) {
        MobEffectInstance cur = player.getEffect(e);
        if (cur == null || cur.getAmplifier() < amp || cur.getAmplifier() == amp && cur.getDuration() < ticks - 25) {
            player.addEffect(new MobEffectInstance(e, ticks, amp, true, false, true));
        }
    }

    @Nullable
    static MobEffect effect(String id) {
        return ForgeRegistries.MOB_EFFECTS.getValue(new ResourceLocation(id.contains(":") ? id : "minecraft:" + id));
    }

    private static Part item(String item, int every, int max) {
        com.google.gson.JsonObject o = new com.google.gson.JsonObject();
        o.addProperty("item", item);
        o.addProperty("every", every);
        o.addProperty("max", max);
        return new Part("trickle", o);
    }

    /** Time for this shadow's next find? (never the moment it is called out: the first time only sets the clock) */
    private static boolean due(LegionRecord r, long now, int seconds) {
        if (now < r.trickleAt) {
            return false;
        }
        boolean first = r.trickleAt == 0L || r.fieldTicks < 200L;
        r.trickleAt = now + seconds * 20L;
        return !first;
    }

    /** Something now and then, while there are fewer than its max in the caller's inventory. */
    private static void trickle(ServerPlayer player, LegionRecord r, Part g, long now) {
        if (now < r.trickleAt) {
            return;
        }
        r.trickleAt = now + g.i("every", 60) * 20L;
        if (r.fieldTicks < 200L) {
            return; // not the moment it is summoned
        }
        Item it = ForgeRegistries.ITEMS.getValue(new ResourceLocation(g.s("item", "minecraft:arrow")));
        if (it == null || it == Items.AIR) {
            return;
        }
        if (player.getInventory().countItem(it) >= g.i("max", 64)) {
            return;
        }
        ItemStack st = new ItemStack(it);
        String potion = g.s("potion", "");
        if (!potion.isEmpty()) {
            Potion pt = ForgeRegistries.POTIONS.getValue(new ResourceLocation(potion));
            if (pt != null) {
                PotionUtils.setPotion(st, pt);
            }
        }
        give(player, st);
    }

    static void give(ServerPlayer player, ItemStack st) {
        if (!st.isEmpty()) {
            ItemHandlerHelper.giveItemToPlayer(player, st);
        }
    }

    private static void loot(ServerPlayer player, ResourceLocation table, net.minecraft.world.level.storage.loot.parameters.LootContextParamSet set) {
        LootTable t = player.server.getLootData().getLootTable(table);
        LootParams params = new LootParams.Builder(player.serverLevel()).withParameter(LootContextParams.THIS_ENTITY, player)
                .withParameter(LootContextParams.ORIGIN, player.position()).create(set);
        for (ItemStack st : t.getRandomItems(params)) {
            give(player, st);
        }
    }

    private static void sense(ServerPlayer player, LegionRecord r, double rr, long now, boolean glow) {
        if (now % 100L >= 20L) {
            return;
        }
        List<Mob> found = new ArrayList<>();
        for (Mob m : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(rr))) {
            if (m instanceof Enemy && m.isAlive() && !Shadows.isShadow(m) && m.distanceTo(player) <= rr) {
                found.add(m);
                if (glow) {
                    m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 110, 0, false, false));
                }
            }
        }
        if (found.isEmpty()) {
            return;
        }
        Mob nearest = found.get(0);
        for (Mob m : found) {
            if (m.distanceToSqr(player) < nearest.distanceToSqr(player)) {
                nearest = m;
            }
        }
        long same = found.stream().filter(m -> m.getType() == found.get(0).getType()).count();
        Mob kind = found.get(0);
        Whispers.say(player, "sense", r.label(), String.valueOf(found.size()),
                "#" + (same == found.size() ? kind.getType().getDescriptionId() : "whisper.dusklegion.hostiles"),
                Whispers.direction(player, nearest.getX(), nearest.getZ()));
    }

    private static void lookout(ServerPlayer player, LegionRecord r, long now) {
        if (now % 60L >= 20L) {
            return;
        }
        Map<Integer, Long> seen = SEEN.computeIfAbsent(player.getUUID(), k -> new HashMap<>());
        seen.values().removeIf(t -> now - t > 2400L);
        for (Mob m : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(28.0D))) {
            if (m instanceof Enemy && m.isAlive() && !Shadows.isShadow(m) && !seen.containsKey(m.getId())) {
                seen.put(m.getId(), now);
                Whispers.say(player, "lookout", r.label(), "#" + m.getType().getDescriptionId(), Whispers.direction(player, m.getX(), m.getZ()));
                return;
            }
        }
    }

    private static void fetch(ServerPlayer player, ServerLevel level, double rr) {
        for (ItemEntity it : level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(rr))) {
            if (!it.isAlive() || it.hasPickUpDelay() || it.getAge() < 20) {
                continue;
            }
            CompoundTag t = new CompoundTag();
            it.saveWithoutId(t);
            if (t.hasUUID("Thrower") && t.getUUID("Thrower").equals(player.getUUID()) && it.getAge() < 6000) {
                continue;
            }
            ItemStack st = it.getItem().copy();
            if (!player.getInventory().add(st)) {
                continue;
            }
            level.sendParticles(DLParticles.ASH.get(), it.getX(), it.getY() + 0.2, it.getZ(), 6, 0.1, 0.1, 0.1, 0.01);
            if (st.isEmpty()) {
                it.discard();
            } else {
                it.setItem(st);
            }
        }
    }

    private static void forage(ServerPlayer player, String table) {
        RandomSource rnd = player.getRandom();
        ItemStack st = switch (table) {
            case "fox" -> rnd.nextInt(10) == 0 ? new ItemStack(new Item[]{Items.EMERALD, Items.FEATHER, Items.RABBIT_FOOT, Items.LEATHER}[rnd.nextInt(4)])
                    : new ItemStack(rnd.nextBoolean() ? Items.SWEET_BERRIES : Items.GLOW_BERRIES, 2 + rnd.nextInt(3));
            case "pig" -> rnd.nextInt(12) == 0 ? new ItemStack(Items.GOLDEN_CARROT)
                    : new ItemStack(new Item[]{Items.CARROT, Items.POTATO, Items.BEETROOT}[rnd.nextInt(3)], 2 + rnd.nextInt(2));
            case "honey" -> rnd.nextBoolean() ? new ItemStack(Items.HONEY_BOTTLE) : new ItemStack(Items.HONEYCOMB, 2);
            case "platypus" -> rnd.nextInt(8) == 0 ? new ItemStack(Items.GOLD_NUGGET, 3) : new ItemStack(Items.REDSTONE, 4 + rnd.nextInt(5));
            case "fruit" -> rnd.nextInt(50) == 0 ? new ItemStack(Items.GOLDEN_APPLE)
                    : new ItemStack(new Item[]{Items.APPLE, Items.SWEET_BERRIES, Items.MELON_SLICE, Items.GLOW_BERRIES}[rnd.nextInt(4)], 1 + rnd.nextInt(3));
            default -> new ItemStack(new Item[]{Items.WHEAT_SEEDS, Items.BONE, Items.STRING, Items.FEATHER, Items.FLINT}[rnd.nextInt(5)], 1 + rnd.nextInt(3));
        };
        give(player, st);
    }

    private static void grow(ServerPlayer player, ServerLevel level) {
        BlockPos c = player.blockPosition();
        int done = 0;
        for (int i = 0; i < 40 && done < 4; i++) {
            BlockPos at = c.offset(player.getRandom().nextInt(13) - 6, player.getRandom().nextInt(5) - 2, player.getRandom().nextInt(13) - 6);
            BlockState st = level.getBlockState(at);
            if ((st.getBlock() instanceof CropBlock || st.getBlock() instanceof StemBlock || st.getBlock() instanceof SweetBerryBushBlock)
                    && st.getBlock() instanceof BonemealableBlock b && b.isValidBonemealTarget(level, at, st, false)) {
                b.performBonemeal(level, level.random, at, st);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.0);
                done++;
            }
        }
    }

    /** Rounds for the TaCZ gun in the caller's hand (read through TaCZ's own index; nothing happens without TaCZ). */
    private static void scavenge(ServerPlayer player, int n) {
        ItemStack gun = player.getMainHandItem();
        CompoundTag tag = gun.getTag();
        if (tag == null || !tag.contains("GunId")) {
            return;
        }
        try {
            Class<?> api = Class.forName("com.tacz.guns.api.TimelessAPI");
            Optional<?> idx = (Optional<?>) api.getMethod("getCommonGunIndex", ResourceLocation.class).invoke(null, new ResourceLocation(tag.getString("GunId")));
            if (idx.isEmpty()) {
                return;
            }
            Object data = idx.get().getClass().getMethod("getGunData").invoke(idx.get());
            Object ammo = data.getClass().getMethod("getAmmoId").invoke(data);
            Item ammoItem = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tacz", "ammo"));
            if (ammo == null || ammoItem == null || ammoItem == Items.AIR) {
                return;
            }
            ItemStack rounds = new ItemStack(ammoItem, Math.min(64, 12 * n));
            rounds.getOrCreateTag().putString("AmmoId", ammo.toString());
            give(player, rounds);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            if (logged++ < 5) {
                DuskLegion.LOGGER.info("Dusk Legion: no rounds to scavenge ({})", ex.toString());
            }
        }
    }

    private static void steady(ServerPlayer player, boolean on) {
        AttributeInstance kb = player.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (kb == null) {
            return;
        }
        boolean has = kb.getModifier(STEADY_ID) != null;
        if (on && !has) {
            kb.addTransientModifier(new AttributeModifier(STEADY_ID, "dusklegion steady", 0.6D, AttributeModifier.Operation.ADDITION));
        } else if (!on && has) {
            kb.removeModifier(STEADY_ID);
        }
    }

    public static void forget(UUID player) {
        ACTIVE.remove(player);
        PARTS.remove(player);
        LAST_POS.remove(player);
        SEEN.remove(player);
    }
}
