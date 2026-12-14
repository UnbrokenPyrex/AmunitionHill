package com.tacztycoon.quest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.util.GsonHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The quest book's contents: chapters of quests on a map, each with tasks and rewards. Read from
 * data/&lt;namespace&gt;/tycoon_quests/*.json (one chapter per file) and sent to clients as the same JSON.
 *
 * <pre>{ "id": "boot_camp", "title": "Boot Camp", "icon": "minecraft:compass", "order": 1, "quests": [
 *   { "id": "iron", "x": 1, "y": 2, "icon": "minecraft:iron_ingot", "title": "Iron Age", "subtitle": "16 iron ingots",
 *     "text": ["..."], "needs": ["plan"],
 *     "tasks": [ { "type": "item", "item": "#forge:ingots/iron", "count": 16 } ],
 *     "rewards": [ { "type": "xp", "count": 3 } ] } ] }</pre>
 *
 * Task types: item (item id or #tag, count; checked in the inventory, not taken), check (ticked in the book), kill (entity
 * id or #tag, count), advancement (id), dimension (id). Reward types: item (item, count), xp (levels), cash (dollars).
 * A quest id is "chapter/quest"; "needs" may name quests of other chapters that way. "disabled": true skips a file.
 */
public final class QuestDefs {
    public static final QuestDefs EMPTY = new QuestDefs(List.of(), "[]");

    public record Task(String type, String target, int count) {
    }

    public record Reward(String type, String target, int count) {
    }

    public record Quest(String id, String chapter, float x, float y, String icon, String title, String subtitle, List<String> text,
                        List<String> needs, List<Task> tasks, List<Reward> rewards) {
    }

    public record Chapter(String id, String title, String icon, int order, String description, List<Quest> quests) {
    }

    public final List<Chapter> chapters;
    public final Map<String, Quest> quests;
    /** The chapters as JSON (what the client gets). */
    public final String json;

    private QuestDefs(List<Chapter> chapters, String json) {
        this.chapters = chapters;
        Map<String, Quest> q = new LinkedHashMap<>();
        for (Chapter c : chapters) {
            for (Quest x : c.quests()) {
                q.put(x.id(), x);
            }
        }
        this.quests = Collections.unmodifiableMap(q);
        this.json = json;
    }

    public Quest quest(String id) {
        return quests.get(id);
    }

    /** Parses a JSON array of chapter objects. */
    public static QuestDefs parse(String json) {
        JsonArray arr = JsonParser.parseString(json).getAsJsonArray();
        List<Chapter> chapters = new ArrayList<>();
        for (JsonElement e : arr) {
            chapters.add(chapter(e.getAsJsonObject()));
        }
        chapters.sort(Comparator.comparingInt(Chapter::order).thenComparing(Chapter::id));
        return new QuestDefs(List.copyOf(chapters), json);
    }

    public static Chapter chapter(JsonObject o) {
        String cid = GsonHelper.getAsString(o, "id");
        List<Quest> quests = new ArrayList<>();
        for (JsonElement e : GsonHelper.getAsJsonArray(o, "quests", new JsonArray())) {
            JsonObject q = e.getAsJsonObject();
            String qid = GsonHelper.getAsString(q, "id");
            List<String> text = new ArrayList<>();
            for (JsonElement t : GsonHelper.getAsJsonArray(q, "text", new JsonArray())) {
                text.add(t.getAsString());
            }
            List<String> needs = new ArrayList<>();
            for (JsonElement n : GsonHelper.getAsJsonArray(q, "needs", new JsonArray())) {
                String s = n.getAsString();
                needs.add(s.contains("/") ? s : cid + "/" + s);
            }
            List<Task> tasks = new ArrayList<>();
            for (JsonElement t : GsonHelper.getAsJsonArray(q, "tasks", new JsonArray())) {
                JsonObject to = t.getAsJsonObject();
                String type = GsonHelper.getAsString(to, "type");
                String target = switch (type) {
                    case "item" -> GsonHelper.getAsString(to, "item");
                    case "kill" -> GsonHelper.getAsString(to, "entity");
                    case "advancement", "dimension" -> GsonHelper.getAsString(to, "id");
                    default -> "";
                };
                tasks.add(new Task(type, target, Math.max(1, GsonHelper.getAsInt(to, "count", 1))));
            }
            List<Reward> rewards = new ArrayList<>();
            for (JsonElement r : GsonHelper.getAsJsonArray(q, "rewards", new JsonArray())) {
                JsonObject ro = r.getAsJsonObject();
                rewards.add(new Reward(GsonHelper.getAsString(ro, "type"), GsonHelper.getAsString(ro, "item", ""),
                        Math.max(1, GsonHelper.getAsInt(ro, "count", 1))));
            }
            quests.add(new Quest(cid + "/" + qid, cid, GsonHelper.getAsFloat(q, "x", 0), GsonHelper.getAsFloat(q, "y", 0),
                    GsonHelper.getAsString(q, "icon", "minecraft:book"), GsonHelper.getAsString(q, "title", qid),
                    GsonHelper.getAsString(q, "subtitle", ""), List.copyOf(text), List.copyOf(needs), List.copyOf(tasks),
                    List.copyOf(rewards)));
        }
        return new Chapter(cid, GsonHelper.getAsString(o, "title", cid), GsonHelper.getAsString(o, "icon", "minecraft:book"),
                GsonHelper.getAsInt(o, "order", 100), GsonHelper.getAsString(o, "description", ""), List.copyOf(quests));
    }
}
