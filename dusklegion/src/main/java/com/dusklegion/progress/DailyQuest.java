package com.dusklegion.progress;

import com.dusklegion.DuskLegion;
import com.dusklegion.config.DLConfig;
import com.dusklegion.data.DuskData;
import com.dusklegion.data.HunterRank;
import com.dusklegion.data.Profile;
import com.dusklegion.data.Progression;
import com.dusklegion.gate.DungeonRun;
import com.dusklegion.gate.Gates;
import com.dusklegion.network.DLNetwork;
import com.dusklegion.network.QuestPacket;
import com.dusklegion.network.SystemPacket;
import com.dusklegion.registry.DLItems;
import com.dusklegion.shadow.Shadows;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.StemGrownBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.AnimalTameEvent;
import net.minecraftforge.event.entity.living.BabyEntitySpawnEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.AnvilRepairEvent;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerXpEvent;
import net.minecraftforge.event.entity.player.TradeWithVillagerEvent;
import net.minecraftforge.event.brewing.PlayerBrewedPotionEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.SleepFinishedTimeEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The System's daily quests. Every in-game day (twenty minutes of play) each hunter of level 2 and up gets three quests
 * from {@link QuestBook}'s pool, each from a different category: a Minor, a Standard and a Major one. They are picked for
 * where the hunter stands and what is going on (a desert brings husks, the sea the drowned, rain storm trials, the evening
 * night hunts, the Nether its own, a TaCZ Tycoon horde day Hold the Line), never ones the hunter just had, and only what
 * the hunter can do (the Nether visited, Tycoon there, an elytra owned...). Each pays experience and a reward; all three
 * in a day pay a stat point (one more every seventh full day). Nothing happens to quests left undone: the next day
 * simply brings new ones.
 */
@Mod.EventBusSubscriber(modid = DuskLegion.MODID)
public final class DailyQuest {
    public static final int DAY = 24000;
    private static final Map<UUID, Vec3> LAST = new HashMap<>();
    private static final Map<UUID, Long> CHUNK = new HashMap<>();
    private static final Map<UUID, Map<String, Double>> CARRY = new HashMap<>();
    private static final Map<UUID, Long> BALANCE = new HashMap<>();
    private static final Map<UUID, Boolean> DIRTY = new HashMap<>();
    private static final Map<UUID, Long> TOLD = new HashMap<>();
    private static final ResourceLocation NETHER_ADV = new ResourceLocation("minecraft", "story/enter_the_nether");

    private DailyQuest() {
    }

    private static boolean on() {
        return DLConfig.COMMON.dailyQuest.get();
    }

    // ------------------------------------------------------------------------------------------------ the day

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer sp) || !on()) {
            return;
        }
        Profile p = DuskData.profile(sp.server, sp.getUUID());
        if (p.level < 2) {
            return;
        }
        long now = sp.server.overworld().getGameTime();
        UUID id = sp.getUUID();
        if (p.questUntil < 0L || now >= p.questUntil) {
            assign(sp, p, now);
        }
        travel(sp, p);
        if (sp.tickCount % 20 == 0) {
            places(sp, p);
            earnings(sp, p);
        }
        if (DIRTY.getOrDefault(id, false) || sp.tickCount % 200 == 0) {
            sync(sp, p, now);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || !on()) {
            return;
        }
        Profile p = DuskData.profile(sp.server, sp.getUUID());
        long now = sp.server.overworld().getGameTime();
        if (p.level >= 2 && (p.questUntil < 0L || now >= p.questUntil)) {
            assign(sp, p, now);
        }
        sync(sp, p, now);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        LAST.remove(id);
        CHUNK.remove(id);
        CARRY.remove(id);
        BALANCE.remove(id);
        DIRTY.remove(id);
        TOLD.remove(id);
    }

    /** Three new quests, a Minor, a Standard and a Major one, from three categories, fitted to the hunter and the moment. */
    static void assign(ServerPlayer sp, Profile p, long now) {
        RandomSource r = sp.getRandom();
        List<QuestDef> pool = new ArrayList<>();
        List<Float> weights = new ArrayList<>();
        for (QuestDef q : QuestBook.ALL) {
            if (q.minLevel() > p.level || !available(sp, q) || p.questRecent.contains(q.id())) {
                continue;
            }
            pool.add(q);
            weights.add(q.weight() * bias(sp, p, q));
        }
        if (pool.size() < 3) { // a very small pool (a lot of quests switched off): let recent ones back in
            for (QuestDef q : QuestBook.ALL) {
                if (q.minLevel() <= p.level && available(sp, q) && !pool.contains(q)) {
                    pool.add(q);
                    weights.add((float) q.weight());
                }
            }
        }
        p.quests.clear();
        Set<QuestDef.Cat> used = EnumSet.noneOf(QuestDef.Cat.class);
        for (int stars = 1; stars <= 3; stars++) {
            float total = 0.0F;
            for (int i = 0; i < pool.size(); i++) {
                if (!used.contains(pool.get(i).cat())) {
                    total += weights.get(i);
                }
            }
            if (total <= 0.0F) {
                break;
            }
            float pick = r.nextFloat() * total;
            QuestDef chosen = null;
            for (int i = 0; i < pool.size(); i++) {
                if (used.contains(pool.get(i).cat())) {
                    continue;
                }
                pick -= weights.get(i);
                if (pick <= 0.0F) {
                    chosen = pool.get(i);
                    break;
                }
            }
            if (chosen == null) {
                for (QuestDef q : pool) {
                    if (!used.contains(q.cat())) {
                        chosen = q;
                    }
                }
            }
            if (chosen == null) {
                break;
            }
            used.add(chosen.cat());
            p.quests.add(make(sp, p, chosen, stars, r));
            p.questRecent.add(chosen.id());
        }
        while (p.questRecent.size() > 12) {
            p.questRecent.remove(0);
        }
        p.questAll = false;
        p.questUntil = now + DAY;
        DuskData.dirty(sp.server);
        StringBuilder ids = new StringBuilder();
        for (ActiveQuest q : p.quests) {
            ids.append(ids.length() == 0 ? "" : ",").append(q.id);
        }
        DLNetwork.sendTo(sp, new SystemPacket(SystemPacket.QUEST_NEW, ids.toString(), "", 0));
        DIRTY.put(sp.getUUID(), true);
        DuskLegion.LOGGER.info("Dusk Legion: daily quests for {}: {}", sp.getName().getString(), ids);
    }

    /** A quest made out for a hunter: its count and its reward, at their level and its slot. */
    static ActiveQuest make(ServerPlayer sp, Profile p, QuestDef def, int stars, RandomSource r) {
        ActiveQuest q = new ActiveQuest();
        q.id = def.id();
        q.stars = stars;
        q.need = def.count(p.level, stars);
        float mult = QuestDef.STARS[stars - 1];
        q.xp = xpFor(p.level, stars);
        int rank = Math.min(4, HunterRank.of(p.level));
        String reward = def.reward();
        if (reward.equals("cash") && !com.dusklegion.compat.TycoonBridge.present()) {
            reward = "stone";
        }
        switch (reward) {
            case "crystal" -> {
                q.item = id(DLItems.MANA_CRYSTAL.get());
                q.count = Math.round((3 + 3 * stars + p.level / 10) * 1.0F);
            }
            case "elixir" -> {
                q.item = id(DLItems.MANA_ELIXIR.get());
                q.count = stars == 3 ? 2 : 1;
            }
            case "sigil" -> {
                q.item = id(DLItems.GATE_SIGIL.get());
                q.count = 1;
                q.tier = Math.min(4, Math.max(0, rank - (stars == 1 ? 1 : 0)));
            }
            case "cash" -> q.cash = Math.max(10, Math.round(DLConfig.COMMON.questCash.get() * (1.0F + 2.0F * HunterRank.of(p.level)) * mult));
            case "supply" -> supply(q, p, stars, r);
            default -> {
                // a mana stone of the hunter's rank (an S-rank stone for an S-rank hunter's Major quest)
                int s = stars == 3 && HunterRank.of(p.level) >= 5 ? 5 : rank;
                q.item = id(DLItems.stone(s));
                q.count = stars == 3 && s < 5 ? 2 : 1;
            }
        }
        return q;
    }

    /** A quest's experience at a level (it follows the hunter's level through the day, not the level it was given at). */
    static long xpFor(int level, int stars) {
        return Math.max(25L, (long) (Progression.xpToNext(level) * 0.11F * QuestDef.STARS[Math.max(0, Math.min(2, stars - 1))]));
    }

    private static void supply(ActiveQuest q, Profile p, int stars, RandomSource r) {
        Object[][] table = {
                {Items.IRON_INGOT, 4 + 4 * stars}, {Items.GOLD_INGOT, 2 + 2 * stars}, {Items.ENDER_PEARL, 1 + stars},
                {Items.GOLDEN_CARROT, 4 + 2 * stars}, {Items.ARROW, 16 + 8 * stars}, {Items.EXPERIENCE_BOTTLE, 4 + 3 * stars},
                {Items.EMERALD, 3 + 3 * stars}, {Items.COOKED_BEEF, 6 + 3 * stars}, {Items.COAL, 12 + 6 * stars},
                {p.level >= 20 ? Items.DIAMOND : Items.LAPIS_LAZULI, p.level >= 20 ? stars : 6 * stars},
                {stars == 3 ? Items.GOLDEN_APPLE : Items.GOLDEN_CARROT, stars == 3 ? 2 : 6},
        };
        Object[] pick = table[r.nextInt(table.length)];
        q.item = id((Item) pick[0]);
        q.count = (int) pick[1];
    }

    private static String id(Item item) {
        ResourceLocation k = ForgeRegistries.ITEMS.getKey(item);
        return k == null ? "" : k.toString();
    }

    /** Can this hunter do this quest at all? */
    static boolean available(ServerPlayer sp, QuestDef q) {
        for (String need : q.req().split(",")) {
            switch (need) {
                case "tycoon" -> {
                    if (!com.dusklegion.compat.TycoonBridge.present()) {
                        return false;
                    }
                }
                case "tacz" -> {
                    if (!ModList.get().isLoaded("tacz")) {
                        return false;
                    }
                }
                case "gates" -> {
                    if (!DLConfig.COMMON.gates.get()) {
                        return false;
                    }
                }
                case "nether" -> {
                    if (!beenToNether(sp)) {
                        return false;
                    }
                }
                case "elytra" -> {
                    if (!sp.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA) && !sp.getInventory().hasAnyOf(Set.of(Items.ELYTRA))) {
                        return false;
                    }
                }
                default -> {
                }
            }
        }
        return true;
    }

    private static boolean beenToNether(ServerPlayer sp) {
        if (sp.level().dimension() == Level.NETHER) {
            return true;
        }
        net.minecraft.advancements.Advancement a = sp.server.getAdvancements().getAdvancement(NETHER_ADV);
        return a != null && sp.getAdvancements().getOrStartProgress(a).isDone();
    }

    /** How much likelier the moment makes a quest: where the hunter stands, the hour, the weather, the war. */
    private static float bias(ServerPlayer sp, Profile p, QuestDef q) {
        float w = 1.0F;
        if (q.minLevel() > 2 && p.level - q.minLevel() < 8) {
            w *= 1.5F; // newly in reach
        }
        if (q.bias().isEmpty()) {
            return w;
        }
        Holder<Biome> biome = sp.level().getBiome(sp.blockPosition());
        boolean biomeHit = false;
        for (String b : q.bias().split(",")) {
            if (b.startsWith("biome:")) {
                String v = b.substring(6);
                if (!biomeHit && (v.startsWith("#") ? biome.is(TagKey.create(Registries.BIOME, new ResourceLocation(v.substring(1))))
                        : biome.is(ResourceKey.create(Registries.BIOME, new ResourceLocation(v))))) {
                    w *= 4.0F;
                    biomeHit = true;
                }
            } else if (b.equals("night")) {
                long tod = sp.server.overworld().getDayTime() % 24000L;
                if (tod >= 9000L && tod < 23000L) {
                    w *= 2.0F;
                }
            } else if (b.equals("rain")) {
                if (sp.level().isRaining()) {
                    w *= 3.0F;
                }
            } else if (b.equals("nether")) {
                if (sp.level().dimension() == Level.NETHER) {
                    w *= 5.0F;
                }
            } else if (b.equals("horde")) {
                if (com.dusklegion.compat.TycoonBridge.hordeIn(sp.server) >= 0L || com.dusklegion.compat.TycoonBridge.stormy(sp.server)) {
                    w *= 6.0F;
                }
            }
        }
        return w;
    }

    // ------------------------------------------------------------------------------------------------ counting

    /** Count n toward every open quest of a kind whose filter takes this subject (an entity type, a tier, a block...). */
    public static void count(ServerPlayer sp, QuestDef.Kind kind, @Nullable Object subject, int n) {
        if (n <= 0 || !on()) {
            return;
        }
        Profile p = DuskData.profile(sp.server, sp.getUUID());
        if (p.level < 2 || p.quests.isEmpty() || sp.server.overworld().getGameTime() >= p.questUntil) {
            return;
        }
        for (ActiveQuest q : p.quests) {
            QuestDef d = q.def();
            if (q.done || d == null || d.kind() != kind || !takes(sp, d, subject)) {
                continue;
            }
            add(sp, p, q, d, n);
        }
    }

    private static void add(ServerPlayer sp, Profile p, ActiveQuest q, QuestDef d, int n) {
        q.have = Math.min(q.need, q.have + n);
        DIRTY.put(sp.getUUID(), true);
        DuskData.dirty(sp.server);
        if (q.have >= q.need) {
            complete(sp, p, q);
            return;
        }
        // a word on the action bar now and then, so the hunter sees it count
        long t = sp.server.overworld().getGameTime();
        Long last = TOLD.get(sp.getUUID());
        if (last == null || t - last >= 40L) {
            TOLD.put(sp.getUUID(), t);
            sp.displayClientMessage(Component.translatable("message.dusklegion.quest_progress", Component.translatable("quest.dusklegion." + q.id),
                    q.have, q.need).withStyle(st -> st.withColor(0x5FD0FF)), true);
        }
    }

    /** Does a quest's filter take this subject? */
    private static boolean takes(ServerPlayer sp, QuestDef d, @Nullable Object subject) {
        String f = d.filter();
        switch (d.kind()) {
            case RAISE -> {
                return subject instanceof EntityType<?> t && raiseMatch(f, t);
            }
            case GATE_CLEAR -> {
                int tier = subject instanceof Integer i ? i : 0;
                return !f.startsWith("min:") || tier >= Integer.parseInt(f.substring(4));
            }
            case MINE, PLACE -> {
                return subject instanceof BlockState s && blockMatch(f, s);
            }
            case HARVEST -> {
                return subject instanceof BlockState s && ripe(s) && (f.equals("crop") || blockMatch(f, s));
            }
            case CRAFT, SMELT, EAT -> {
                return subject instanceof ItemStack s && itemMatch(f, s);
            }
            case DIMENSION -> {
                return subject instanceof ResourceKey<?> k && k.location().toString().equals(f);
            }
            default -> {
                return true;
            }
        }
    }

    private static boolean raiseMatch(String f, EntityType<?> t) {
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(t);
        for (String tok : f.split(",")) {
            boolean hit = switch (tok) {
                case "any" -> true;
                case "monster" -> t.getCategory() == MobCategory.MONSTER;
                case "creature" -> t.getCategory() != MobCategory.MONSTER;
                case "gate" -> id != null && id.getNamespace().equals(DuskLegion.MODID);
                default -> tok.startsWith("#") ? t.is(TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation(tok.substring(1))))
                        : id != null && id.toString().equals(tok);
            };
            if (hit) {
                return true;
            }
        }
        return false;
    }

    private static boolean blockMatch(String f, BlockState s) {
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(s.getBlock());
        for (String tok : f.split(",")) {
            if (tok.equals("any") || (tok.startsWith("#") ? s.is(TagKey.create(Registries.BLOCK, new ResourceLocation(tok.substring(1))))
                    : id != null && id.toString().equals(tok))) {
                return true;
            }
        }
        return false;
    }

    private static boolean itemMatch(String f, ItemStack s) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(s.getItem());
        for (String tok : f.split(",")) {
            if (tok.equals("any") || (tok.equals("food") && s.isEdible())
                    || (tok.startsWith("#") ? s.is(TagKey.create(Registries.ITEM, new ResourceLocation(tok.substring(1))))
                    : id != null && id.toString().equals(tok))) {
                return true;
            }
        }
        return false;
    }

    /** A crop worth the name: fully grown (a melon or a pumpkin always is). */
    private static boolean ripe(BlockState s) {
        Block b = s.getBlock();
        if (b instanceof CropBlock c) {
            return c.isMaxAge(s);
        }
        if (b instanceof StemGrownBlock) {
            return true;
        }
        if (b instanceof NetherWartBlock) {
            return s.getValue(NetherWartBlock.AGE) >= 3;
        }
        if (b instanceof CocoaBlock) {
            return s.getValue(CocoaBlock.AGE) >= 2;
        }
        return false;
    }

    private static boolean entityMatch(String f, LivingEntity e) {
        if (Shadows.isShadow(e)) {
            return false;
        }
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(e.getType());
        for (String tok : f.split(",")) {
            boolean hit = switch (tok) {
                case "hostile" -> e instanceof Enemy;
                case "undead" -> e.getMobType() == MobType.UNDEAD;
                case "arthropod" -> e.getMobType() == MobType.ARTHROPOD;
                case "illager" -> e.getMobType() == MobType.ILLAGER
                        || e.getType().is(TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation("minecraft", "raiders")));
                case "animal" -> e instanceof Animal;
                case "creature" -> !(e instanceof Enemy);
                case "gate" -> e.getPersistentData().contains(DungeonRun.TAG) || e instanceof com.dusklegion.beast.GateBeast
                        || e instanceof com.dusklegion.boss.GateBoss || (e instanceof Enemy && e.level().dimension() == Gates.DUNGEON);
                case "beast" -> e instanceof com.dusklegion.beast.GateBeast;
                case "lieutenant" -> e.getPersistentData().getBoolean(DungeonRun.LIEUTENANT);
                case "tycoon" -> e instanceof Enemy && id != null && id.getNamespace().equals("tacztycoon");
                default -> tok.startsWith("#") ? e.getType().is(TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation(tok.substring(1))))
                        : id != null && id.toString().equals(tok);
            };
            if (hit) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------------------------------------ the events

    /** A death counts for whoever killed it, or for the caller of the shadow that did (as each quest's conditions allow). */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onKill(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || !on() || Shadows.isShadow(victim) || victim instanceof ServerPlayer) {
            return;
        }
        DamageSource src = event.getSource();
        Entity k = src.getEntity();
        ServerPlayer sp = null;
        boolean byShadow = false;
        if (k instanceof ServerPlayer p) {
            sp = p;
        } else if (k != null && Shadows.isShadow(k) && k.getServer() != null) {
            UUID o = Shadows.owner(k);
            sp = o == null ? null : k.getServer().getPlayerList().getPlayer(o);
            byShadow = true;
        }
        if (sp == null) {
            return;
        }
        Profile p = DuskData.profile(sp.server, sp.getUUID());
        if (p.level < 2 || p.quests.isEmpty()) {
            return;
        }
        for (ActiveQuest q : p.quests) {
            QuestDef d = q.def();
            if (q.done || d == null || d.kind() != QuestDef.Kind.KILL || !entityMatch(d.filter(), victim)
                    || !killHolds(d, sp, victim, src, byShadow)) {
                continue;
            }
            add(sp, p, q, d, 1);
        }
    }

    private static boolean killHolds(QuestDef d, ServerPlayer sp, LivingEntity victim, DamageSource src, boolean byShadow) {
        if (d.has("own") && byShadow) {
            return false;
        }
        if (d.has("shadow") && !byShadow) {
            return false;
        }
        Level lv = victim.level();
        if (d.has("night") && !night(sp)) {
            return false;
        }
        if (d.has("rain") && !lv.isRaining()) {
            return false;
        }
        if (d.has("nether") && lv.dimension() != Level.NETHER) {
            return false;
        }
        if (d.has("overworld") && lv.dimension() != Level.OVERWORLD) {
            return false;
        }
        if (d.has("gate") && lv.dimension() != Gates.DUNGEON) {
            return false;
        }
        Entity direct = src.getDirectEntity();
        if (d.has("bow") && !(direct instanceof AbstractArrow)) {
            return false;
        }
        if (d.has("melee") && (direct != sp || src.is(DamageTypeTags.IS_PROJECTILE) || src.is(DamageTypeTags.IS_EXPLOSION))) {
            return false;
        }
        if (d.has("explosion") && !src.is(DamageTypeTags.IS_EXPLOSION)) {
            return false;
        }
        if (d.has("gun")) {
            ResourceLocation did = direct == null ? null : ForgeRegistries.ENTITY_TYPES.getKey(direct.getType());
            boolean bullet = did != null && did.getNamespace().equals("tacz");
            if (!bullet && !(direct == sp && com.dusklegion.compat.TycoonBridge.isGun(sp.getMainHandItem()))) {
                return false;
            }
        }
        if (d.has("burning") && !sp.isOnFire()) {
            return false;
        }
        if (d.has("low") && sp.getHealth() > sp.getMaxHealth() / 3.0F) {
            return false;
        }
        Integer far = d.num("far"), near = d.num("near"), above = d.num("above"), below = d.num("below");
        double dist = sp.distanceTo(victim);
        if (far != null && (byShadow || dist < far)) {
            return false;
        }
        if (near != null && (byShadow || dist > near)) {
            return false;
        }
        if (above != null && sp.getY() - victim.getY() < above) {
            return false;
        }
        return below == null || victim.getY() < below;
    }

    private static boolean night(ServerPlayer sp) {
        long tod = sp.server.overworld().getDayTime() % 24000L;
        return tod >= 13000L && tod < 23000L;
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer sp && !sp.isCreative()) {
            count(sp, QuestDef.Kind.MINE, event.getState(), 1);
            count(sp, QuestDef.Kind.HARVEST, event.getState(), 1);
        }
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && !sp.isCreative()) {
            count(sp, QuestDef.Kind.PLACE, event.getPlacedBlock(), 1);
        }
    }

    @SubscribeEvent
    public static void onCraft(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            count(sp, QuestDef.Kind.CRAFT, event.getCrafting(), Math.max(1, event.getCrafting().getCount()));
        }
    }

    @SubscribeEvent
    public static void onSmelt(PlayerEvent.ItemSmeltedEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            count(sp, QuestDef.Kind.SMELT, event.getSmelting(), Math.max(1, event.getSmelting().getCount()));
        }
    }

    @SubscribeEvent
    public static void onFish(ItemFishedEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && !event.isCanceled()) {
            count(sp, QuestDef.Kind.FISH, null, 1);
        }
    }

    @SubscribeEvent
    public static void onBreed(BabyEntitySpawnEvent event) {
        if (event.getCausedByPlayer() instanceof ServerPlayer sp && event.getChild() != null) {
            count(sp, QuestDef.Kind.BREED, null, 1);
        }
    }

    @SubscribeEvent
    public static void onTame(AnimalTameEvent event) {
        if (event.getTamer() instanceof ServerPlayer sp) {
            count(sp, QuestDef.Kind.TAME, null, 1);
        }
    }

    @SubscribeEvent
    public static void onTrade(TradeWithVillagerEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            count(sp, QuestDef.Kind.TRADE, null, 1);
        }
    }

    @SubscribeEvent
    public static void onBrew(PlayerBrewedPotionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            count(sp, QuestDef.Kind.BREW, null, 1);
        }
    }

    @SubscribeEvent
    public static void onAnvil(AnvilRepairEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            count(sp, QuestDef.Kind.ANVIL, null, 1);
        }
    }

    @SubscribeEvent
    public static void onEat(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || !event.getItem().isEdible()) {
            return;
        }
        count(sp, QuestDef.Kind.EAT, event.getItem(), 1);
        Profile p = DuskData.profile(sp.server, sp.getUUID());
        String id = id(event.getItem().getItem());
        for (ActiveQuest q : p.quests) {
            QuestDef d = q.def();
            if (!q.done && d != null && d.kind() == QuestDef.Kind.EAT_DISTINCT && q.seen.add(id)) {
                add(sp, p, q, d, 1);
            }
        }
    }

    @SubscribeEvent
    public static void onXp(PlayerXpEvent.PickupXp event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            count(sp, QuestDef.Kind.XP, null, event.getOrb().getValue());
        }
    }

    @SubscribeEvent
    public static void onSleep(SleepFinishedTimeEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            for (ServerPlayer sp : level.players()) {
                if (sp.isSleeping()) {
                    count(sp, QuestDef.Kind.SLEEP, null, 1);
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0.0F) {
            return;
        }
        LivingEntity victim = event.getEntity();
        if (victim instanceof ServerPlayer sp) {
            carry(sp, QuestDef.Kind.DAMAGE_TAKEN, "taken", Math.min(event.getAmount(), sp.getHealth()));
        } else if (event.getSource().getEntity() instanceof ServerPlayer sp && victim instanceof Enemy && !Shadows.isShadow(victim)) {
            carry(sp, QuestDef.Kind.DAMAGE_DEALT, "dealt", Math.min(event.getAmount(), victim.getHealth()));
        }
    }

    /** Fractions kept over (metres, damage), counted when they make a whole one. */
    private static void carry(ServerPlayer sp, QuestDef.Kind kind, String key, double amount) {
        Map<String, Double> m = CARRY.computeIfAbsent(sp.getUUID(), u -> new HashMap<>());
        double v = m.getOrDefault(key, 0.0D) + amount;
        int whole = (int) v;
        m.put(key, v - whole);
        if (whole > 0) {
            count(sp, kind, null, whole);
        }
    }

    /** Metres travelled, by how, and new chunks walked. */
    private static void travel(ServerPlayer sp, Profile p) {
        UUID id = sp.getUUID();
        Vec3 pos = sp.position();
        Vec3 last = LAST.put(id, pos);
        if (last == null || p.quests.isEmpty()) {
            return;
        }
        Entity v = sp.getVehicle();
        boolean elytra = sp.isFallFlying();
        boolean swim = v == null && sp.isInWater() && !elytra;
        boolean flying = sp.getAbilities().flying;
        double dx = pos.x - last.x, dz = pos.z - last.z, dy = pos.y - last.y;
        double flat = Math.sqrt(dx * dx + dz * dz);
        double full = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (full > 0.001D && full < 6.0D && !flying) {
            String mode;
            if (elytra) {
                mode = "elytra";
            } else if (v != null) {
                ResourceLocation vid = ForgeRegistries.ENTITY_TYPES.getKey(v.getType());
                mode = vid != null && vid.getNamespace().equals("tacztycoon") ? "vehicle" : v instanceof Boat ? "boat"
                        : v instanceof AbstractMinecart ? "minecart" : v instanceof LivingEntity ? "mount" : "ride";
            } else if (swim) {
                mode = "swim";
            } else {
                mode = sp.isSprinting() ? "sprint" : "foot";
            }
            for (ActiveQuest q : p.quests) {
                QuestDef d = q.def();
                if (q.done || d == null || d.kind() != QuestDef.Kind.TRAVEL) {
                    continue;
                }
                String f = d.filter();
                boolean fits = f.equals(mode) || f.equals("any") || (f.equals("foot") && mode.equals("sprint"));
                if (!fits || (d.has("night") && !night(sp)) || (d.has("rain") && !sp.level().isRaining())) {
                    continue;
                }
                double metres = mode.equals("elytra") || mode.equals("swim") ? full : flat;
                Map<String, Double> m = CARRY.computeIfAbsent(id, u -> new HashMap<>());
                double acc = m.getOrDefault(q.id, 0.0D) + metres;
                int whole = (int) acc;
                m.put(q.id, acc - whole);
                if (whole > 0) {
                    add(sp, p, q, d, whole);
                }
            }
        }
        // a chunk not walked yet today
        long chunk = sp.chunkPosition().toLong();
        Long was = CHUNK.put(id, chunk);
        if (was != null && was != chunk) {
            String key = sp.level().dimension().location() + "@" + sp.chunkPosition().x + "," + sp.chunkPosition().z;
            boolean onFoot = v == null && !elytra && !flying;
            for (ActiveQuest q : p.quests) {
                QuestDef d = q.def();
                if (!q.done && d != null && d.kind() == QuestDef.Kind.CHUNKS && (!d.has("foot") || onFoot) && q.seen.add(key)) {
                    add(sp, p, q, d, 1);
                }
            }
        }
    }

    /** Biomes stood in, depths and heights reached, worlds set foot in. */
    private static void places(ServerPlayer sp, Profile p) {
        BlockPos at = sp.blockPosition();
        String biome = sp.level().getBiome(at).unwrapKey().map(k -> k.location().toString()).orElse("");
        for (ActiveQuest q : p.quests) {
            QuestDef d = q.def();
            if (q.done || d == null) {
                continue;
            }
            switch (d.kind()) {
                case BIOMES -> {
                    if (!biome.isEmpty() && q.seen.add(biome)) {
                        add(sp, p, q, d, 1);
                    }
                }
                case DEPTH -> {
                    if (sp.getY() <= Integer.parseInt(d.arg())) {
                        add(sp, p, q, d, 1);
                    }
                }
                case HEIGHT -> {
                    if (sp.getY() >= Integer.parseInt(d.arg())) {
                        add(sp, p, q, d, 1);
                    }
                }
                case DIMENSION -> {
                    if (sp.level().dimension().location().toString().equals(d.filter())) {
                        add(sp, p, q, d, 1);
                    }
                }
                default -> {
                }
            }
        }
    }

    /** With TaCZ Tycoon: money earned (the balance going up) counts toward the earning quests. */
    private static void earnings(ServerPlayer sp, Profile p) {
        boolean wants = false;
        for (ActiveQuest q : p.quests) {
            QuestDef d = q.def();
            wants |= !q.done && d != null && d.kind() == QuestDef.Kind.EARN;
        }
        if (!wants) {
            BALANCE.remove(sp.getUUID());
            return;
        }
        long cents = com.dusklegion.compat.TycoonBridge.balance(sp);
        if (cents < 0L) {
            return;
        }
        Long was = BALANCE.put(sp.getUUID(), cents);
        if (was != null && cents > was) {
            carry(sp, QuestDef.Kind.EARN, "earned", (cents - was) / 100.0D);
        }
    }

    // ------------------------------------------------------------------------------------------------ rewards

    private static void complete(ServerPlayer sp, Profile p, ActiveQuest q) {
        q.done = true;
        q.xp = Math.max(q.xp, xpFor(p.level, q.stars));
        Ascension.giveXp(sp, q.xp);
        if (!q.item.isEmpty() && q.count > 0) {
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(q.item));
            if (item != null && item != Items.AIR) {
                ItemStack stack = q.tier >= 0 ? com.dusklegion.item.GateSigilItem.of(item, com.dusklegion.gate.GateTier.byIndex(q.tier))
                        : new ItemStack(item);
                stack.setCount(Math.min(q.count, stack.getMaxStackSize()));
                ItemHandlerHelper.giveItemToPlayer(sp, stack);
            }
        }
        if (q.cash > 0) {
            com.dusklegion.compat.TycoonBridge.payBounty(sp, q.cash, "a daily quest");
        }
        sp.serverLevel().playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7F, 1.5F);
        DLNetwork.sendTo(sp, new SystemPacket(SystemPacket.QUEST_DONE, q.id, q.xp + "," + q.item + "," + q.count + "," + q.cash, q.stars));
        DuskLegion.LOGGER.info("Dusk Legion: {} completes the daily quest {}", sp.getName().getString(), q.id);
        boolean all = !p.quests.isEmpty();
        for (ActiveQuest o : p.quests) {
            all &= o.done;
        }
        if (all && !p.questAll) {
            p.questAll = true;
            p.questDays++;
            int points = 1 + (p.questDays % 7 == 0 ? 1 : 0);
            p.points += points;
            DLNetwork.sendTo(sp, new SystemPacket(SystemPacket.QUEST_ALL, String.valueOf(points), String.valueOf(p.questDays), p.questDays));
            sp.serverLevel().playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.6F, 1.2F);
            DuskLegion.LOGGER.info("Dusk Legion: {} completes all three daily quests ({} full days)", sp.getName().getString(), p.questDays);
        }
        Ascension.sync(sp);
        DuskData.dirty(sp.server);
        DIRTY.put(sp.getUUID(), true);
    }

    public static void sync(ServerPlayer sp, Profile p, long now) {
        DIRTY.put(sp.getUUID(), false);
        boolean active = on() && p.level >= 2 && p.questUntil > now && !p.quests.isEmpty();
        List<QuestPacket.Entry> list = new ArrayList<>();
        for (ActiveQuest q : p.quests) {
            QuestDef d = q.def();
            list.add(new QuestPacket.Entry(q.id, d == null ? "" : d.cat().name().toLowerCase(java.util.Locale.ROOT), q.have, q.need, q.done,
                    q.stars, q.done ? q.xp : Math.max(q.xp, xpFor(p.level, q.stars)), q.item, q.count, q.tier, q.cash, d == null ? "" : d.arg()));
        }
        DLNetwork.sendTo(sp, new QuestPacket(active, list, (int) Math.max(0L, p.questUntil - now), p.questDays, p.questAll));
    }

    // ------------------------------------------------------------------------------------------------ admin and tests

    /** For the admin command and tests: finish today's quests now. */
    public static void finishNow(ServerPlayer sp) {
        Profile p = DuskData.profile(sp.server, sp.getUUID());
        long now = sp.server.overworld().getGameTime();
        if (p.questUntil <= now || p.quests.isEmpty()) {
            assign(sp, p, now);
        }
        for (ActiveQuest q : new ArrayList<>(p.quests)) {
            QuestDef d = q.def();
            if (!q.done && d != null) {
                q.have = Math.max(0, q.need - 1);
                add(sp, p, q, d, 1);
            }
        }
    }

    /** For the admin command and tests: the day's quests replaced now (nothing happens for the ones left undone). */
    public static void expireNow(ServerPlayer sp) {
        Profile p = DuskData.profile(sp.server, sp.getUUID());
        assign(sp, p, sp.server.overworld().getGameTime());
        sync(sp, p, sp.server.overworld().getGameTime());
    }

    /** For the admin command and tests: put a quest into today's Minor slot. */
    public static boolean give(ServerPlayer sp, String id) {
        QuestDef d = QuestBook.byId(id);
        if (d == null) {
            return false;
        }
        Profile p = DuskData.profile(sp.server, sp.getUUID());
        long now = sp.server.overworld().getGameTime();
        if (p.questUntil <= now || p.quests.isEmpty()) {
            assign(sp, p, now);
        }
        ActiveQuest q = make(sp, p, d, 1, sp.getRandom());
        if (p.quests.isEmpty()) {
            p.quests.add(q);
        } else {
            p.quests.set(0, q);
        }
        p.questAll = false;
        DuskData.dirty(sp.server);
        sync(sp, p, now);
        DuskLegion.LOGGER.info("Dusk Legion: {} is given the daily quest {} ({})", sp.getName().getString(), id, q.need);
        return true;
    }

    /** Every quest's ids, tags, biomes and numbers checked against the game as it is loaded; problems logged. */
    public static int validate(net.minecraft.server.MinecraftServer server) {
        int bad = 0;
        for (QuestDef q : QuestBook.ALL) {
            List<String> errs = new ArrayList<>();
            for (String tok : q.filter().split(",")) {
                check(server, q, tok, errs);
            }
            for (String b : q.bias().split(",")) {
                if (b.startsWith("biome:")) {
                    String v = b.substring(6);
                    var reg = server.registryAccess().registryOrThrow(Registries.BIOME);
                    if (v.startsWith("#") ? reg.getTag(TagKey.create(Registries.BIOME, new ResourceLocation(v.substring(1)))).isEmpty()
                            : !reg.containsKey(new ResourceLocation(v))) {
                        errs.add("no biome " + v);
                    }
                }
            }
            if ((q.kind() == QuestDef.Kind.DEPTH || q.kind() == QuestDef.Kind.HEIGHT)) {
                try {
                    Integer.parseInt(q.arg());
                } catch (NumberFormatException e) {
                    errs.add("no Y in arg");
                }
            }
            if (q.count(2, 1) < 1 || q.count(100, 3) < 1) {
                errs.add("bad count");
            }
            if (!errs.isEmpty()) {
                bad++;
                DuskLegion.LOGGER.warn("Dusk Legion: daily quest {} has problems: {}", q.id(), errs);
            }
        }
        return bad;
    }

    private static void check(net.minecraft.server.MinecraftServer server, QuestDef q, String tok, List<String> errs) {
        if (tok.isEmpty() || Set.of("any", "hostile", "undead", "arthropod", "illager", "animal", "creature", "gate", "beast", "lieutenant",
                "tycoon", "monster", "crop", "food", "foot", "sprint", "swim", "boat", "mount", "elytra", "vehicle", "minecart").contains(tok)
                || tok.startsWith("min:")) {
            return;
        }
        boolean tag = tok.startsWith("#");
        ResourceLocation rl = ResourceLocation.tryParse(tag ? tok.substring(1) : tok);
        if (rl == null) {
            errs.add("bad id " + tok);
            return;
        }
        switch (q.kind()) {
            case KILL, RAISE -> {
                if (tag ? server.registryAccess().registryOrThrow(Registries.ENTITY_TYPE).getTag(TagKey.create(Registries.ENTITY_TYPE, rl)).isEmpty()
                        : !ForgeRegistries.ENTITY_TYPES.containsKey(rl)) {
                    errs.add("no entity " + tok);
                }
            }
            case MINE, HARVEST, PLACE -> {
                if (tag ? server.registryAccess().registryOrThrow(Registries.BLOCK).getTag(TagKey.create(Registries.BLOCK, rl)).isEmpty()
                        : !ForgeRegistries.BLOCKS.containsKey(rl)) {
                    errs.add("no block " + tok);
                }
            }
            case CRAFT, SMELT, EAT -> {
                if (tag ? server.registryAccess().registryOrThrow(Registries.ITEM).getTag(TagKey.create(Registries.ITEM, rl)).isEmpty()
                        : !ForgeRegistries.ITEMS.containsKey(rl)) {
                    errs.add("no item " + tok);
                }
            }
            case DIMENSION -> {
                if (server.getLevel(ResourceKey.create(Registries.DIMENSION, rl)) == null) {
                    errs.add("no world " + tok);
                }
            }
            default -> {
            }
        }
    }
}
