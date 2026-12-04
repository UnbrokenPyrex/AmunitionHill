package com.tacztycoon.advancement;

import com.google.gson.JsonObject;
import com.tacztycoon.TaczTycoon;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.critereon.AbstractCriterionTriggerInstance;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.DeserializationContext;
import net.minecraft.advancements.critereon.SerializationContext;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.GsonHelper;

/**
 * One trigger for every Tycoon milestone: {"trigger": "tacztycoon:event", "conditions": {"event": "order", "min": 10}}.
 * Code fires {@link #fire(ServerPlayer, String, long)} with an event name and a number (a count, an amount, a level).
 */
public class TycoonTrigger extends SimpleCriterionTrigger<TycoonTrigger.Instance> {
    static final ResourceLocation ID = TaczTycoon.id("event");
    public static final TycoonTrigger INSTANCE = new TycoonTrigger();
    private static boolean registered;

    public static synchronized void register() {
        if (!registered) {
            registered = true;
            CriteriaTriggers.register(INSTANCE);
        }
    }

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    protected Instance createInstance(JsonObject json, ContextAwarePredicate player, DeserializationContext context) {
        return new Instance(player, GsonHelper.getAsString(json, "event"), GsonHelper.getAsLong(json, "min", Long.MIN_VALUE));
    }

    public static void fire(ServerPlayer player, String event, long value) {
        if (registered && player != null) {
            INSTANCE.trigger(player, i -> i.matches(event, value));
        }
    }

    public static void fire(ServerPlayer player, String event) {
        fire(player, event, 1L);
    }

    public static class Instance extends AbstractCriterionTriggerInstance {
        private final String event;
        private final long min;

        public Instance(ContextAwarePredicate player, String event, long min) {
            super(ID, player);
            this.event = event;
            this.min = min;
        }

        boolean matches(String e, long value) {
            return event.equals(e) && value >= min;
        }

        @Override
        public JsonObject serializeToJson(SerializationContext context) {
            JsonObject json = super.serializeToJson(context);
            json.addProperty("event", event);
            if (min != Long.MIN_VALUE) {
                json.addProperty("min", min);
            }
            return json;
        }
    }
}
