package com.dusklegion.nature;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** One half of a nature (its art or its gift): a building-block id and its numbers. */
public record Part(String id, JsonObject p) {
    public static final Part NONE = new Part("", new JsonObject());

    public double d(String key, double def) {
        JsonElement e = p.get(key);
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber() ? e.getAsDouble() : def;
    }

    public int i(String key, int def) {
        return (int) Math.round(d(key, def));
    }

    public float f(String key, float def) {
        return (float) d(key, def);
    }

    public String s(String key, String def) {
        JsonElement e = p.get(key);
        return e != null && e.isJsonPrimitive() ? e.getAsString() : def;
    }

    public boolean b(String key) {
        JsonElement e = p.get(key);
        return e != null && e.isJsonPrimitive() && e.getAsBoolean();
    }

    public JsonArray list(String key) {
        JsonElement e = p.get(key);
        return e != null && e.isJsonArray() ? e.getAsJsonArray() : new JsonArray();
    }

    public boolean is(String id) {
        return this.id.equals(id);
    }
}
