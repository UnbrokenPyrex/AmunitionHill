package com.dusklegion.nature;

/** What a shadow is beyond its bite: its fighting art, its gift for the rest of life, and how it carries itself. */
public record Nature(String key, String temper, Part art, Part gift) {
    /** The lang prefix for its names and words, e.g. nature.dusklegion.minecraft.cow */
    public String lang() {
        return "nature.dusklegion." + key.replace(':', '.');
    }
}
