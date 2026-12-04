package com.tacztycoon.economy;

import com.google.gson.JsonElement;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;

public final class JsonNbt {
    private JsonNbt() {
    }

    /** Accepts either an SNBT string ("{GunId:\"tacz:ak47\"}") or a JSON object. */
    public static CompoundTag parse(JsonElement element) throws CommandSyntaxException {
        String snbt = element.isJsonObject() ? element.toString() : element.getAsString();
        return TagParser.parseTag(snbt);
    }
}
