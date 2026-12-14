package com.tacztycoon.quest;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.tacztycoon.TaczTycoon;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Loads the quest book from data/&lt;namespace&gt;/tycoon_quests/*.json (see {@link QuestDefs}). */
public final class QuestRegistry extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().create();
    public static final QuestRegistry INSTANCE = new QuestRegistry();

    private volatile QuestDefs defs = QuestDefs.EMPTY;

    private QuestRegistry() {
        super(GSON, "tycoon_quests");
    }

    public QuestDefs defs() {
        return defs;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        JsonArray all = new JsonArray();
        List<ResourceLocation> ids = new ArrayList<>(files.keySet());
        ids.sort(Comparator.comparing(ResourceLocation::toString));
        Set<String> seen = new HashSet<>();
        for (ResourceLocation id : ids) {
            try {
                JsonObject o = GsonHelper.convertToJsonObject(files.get(id), "quest chapter");
                if (GsonHelper.getAsBoolean(o, "disabled", false) || !o.has("quests")) {
                    continue;
                }
                if (!o.has("id")) {
                    o.addProperty("id", id.getPath());
                }
                String cid = GsonHelper.getAsString(o, "id");
                if (!seen.add(cid)) {
                    TaczTycoon.LOGGER.error("TaCZ Tycoon quests: problem: chapter {} is defined twice ({})", cid, id);
                    continue;
                }
                QuestDefs.chapter(o); // throws if malformed
                all.add(o);
            } catch (Exception e) {
                TaczTycoon.LOGGER.error("TaCZ Tycoon quests: problem: could not read {}", id, e);
            }
        }
        defs = QuestDefs.parse(GSON.toJson(all));
        TaczTycoon.LOGGER.info("TaCZ Tycoon quests: {} chapters, {} quests loaded", defs.chapters.size(), defs.quests.size());
    }

    /** Logs everything the book names that is not in the game (run once the server is up: advancements need it). */
    public int validate(MinecraftServer server) {
        int problems = 0;
        for (QuestDefs.Quest q : defs.quests.values()) {
            List<String> bad = new ArrayList<>();
            if (!itemOk(q.icon())) {
                bad.add("icon " + q.icon());
            }
            for (String n : q.needs()) {
                if (defs.quest(n) == null) {
                    bad.add("needs " + n);
                }
            }
            for (QuestDefs.Task t : q.tasks()) {
                switch (t.type()) {
                    case "item" -> {
                        if (!t.target().startsWith("#") && !itemOk(t.target())) {
                            bad.add("item " + t.target());
                        }
                    }
                    case "kill" -> {
                        if (!t.target().startsWith("#") && !ForgeRegistries.ENTITY_TYPES.containsKey(ResourceLocation.tryParse(t.target()))) {
                            bad.add("entity " + t.target());
                        }
                    }
                    case "advancement" -> {
                        ResourceLocation a = ResourceLocation.tryParse(t.target());
                        if (a == null || server.getAdvancements().getAdvancement(a) == null) {
                            bad.add("advancement " + t.target());
                        }
                    }
                    case "dimension", "check" -> {
                    }
                    default -> bad.add("task type " + t.type());
                }
            }
            for (QuestDefs.Reward r : q.rewards()) {
                if (r.type().equals("item") && !itemOk(r.target())) {
                    bad.add("reward " + r.target());
                } else if (!r.type().equals("item") && !r.type().equals("xp") && !r.type().equals("cash")) {
                    bad.add("reward type " + r.type());
                }
            }
            for (String b : bad) {
                TaczTycoon.LOGGER.error("TaCZ Tycoon quests: problem: {} names an unknown {}", q.id(), b);
                problems++;
            }
        }
        for (QuestDefs.Chapter c : defs.chapters) {
            if (!itemOk(c.icon())) {
                TaczTycoon.LOGGER.error("TaCZ Tycoon quests: problem: chapter {} has an unknown icon {}", c.id(), c.icon());
                problems++;
            }
        }
        TaczTycoon.LOGGER.info("TaCZ Tycoon quests: checked {} quests, {} problems", defs.quests.size(), problems);
        return problems;
    }

    private static boolean itemOk(String id) {
        int brace = id.indexOf('{');
        ResourceLocation rl = ResourceLocation.tryParse(brace > 0 ? id.substring(0, brace) : id);
        return rl != null && ForgeRegistries.ITEMS.containsKey(rl);
    }

    static boolean entityMatches(String target, EntityType<?> type) {
        if (target.startsWith("#")) {
            ResourceLocation tag = ResourceLocation.tryParse(target.substring(1));
            return tag != null && type.is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, tag));
        }
        return target.equals(String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(type)));
    }
}
