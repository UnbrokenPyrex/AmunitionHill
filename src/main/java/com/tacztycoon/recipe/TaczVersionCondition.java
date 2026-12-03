package com.tacztycoon.recipe;

import com.google.gson.JsonObject;
import com.tacztycoon.TaczTycoon;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraftforge.common.crafting.conditions.ICondition;
import net.minecraftforge.common.crafting.conditions.IConditionSerializer;
import net.minecraftforge.fml.ModList;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

/**
 * Recipe condition: {"type": "tacztycoon:tacz_version", "min": "1.1.8"}.
 * Guns that only exist in newer TaCZ releases are gated with this so older installs never get broken items.
 */
public record TaczVersionCondition(String min) implements ICondition {
    public static final ResourceLocation NAME = TaczTycoon.id("tacz_version");

    @Override
    public ResourceLocation getID() {
        return NAME;
    }

    @Override
    public boolean test(IContext context) {
        return isAtLeast(min);
    }

    public static boolean isAtLeast(String min) {
        return ModList.get().getModContainerById("tacz")
                .map(c -> c.getModInfo().getVersion().compareTo(new DefaultArtifactVersion(min)) >= 0)
                .orElse(false);
    }

    @Override
    public String toString() {
        return "tacz_version(\"" + min + "\")";
    }

    public static final class Serializer implements IConditionSerializer<TaczVersionCondition> {
        public static final Serializer INSTANCE = new Serializer();

        @Override
        public void write(JsonObject json, TaczVersionCondition value) {
            json.addProperty("min", value.min());
        }

        @Override
        public TaczVersionCondition read(JsonObject json) {
            return new TaczVersionCondition(GsonHelper.getAsString(json, "min"));
        }

        @Override
        public ResourceLocation getID() {
            return NAME;
        }
    }
}
