package com.tacztycoon.config;

import net.minecraftforge.common.ForgeConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

import java.util.List;

public final class TycoonConfig {
    public static final Common COMMON;
    public static final ForgeConfigSpec COMMON_SPEC;
    public static final Client CLIENT;
    public static final ForgeConfigSpec CLIENT_SPEC;

    static {
        Pair<Common, ForgeConfigSpec> common = new ForgeConfigSpec.Builder().configure(Common::new);
        COMMON = common.getLeft();
        COMMON_SPEC = common.getRight();
        Pair<Client, ForgeConfigSpec> client = new ForgeConfigSpec.Builder().configure(Client::new);
        CLIENT = client.getLeft();
        CLIENT_SPEC = client.getRight();
    }

    private TycoonConfig() {
    }

    public static final class Common {
        public final ForgeConfigSpec.DoubleValue startingBalance;
        public final ForgeConfigSpec.DoubleValue sellMultiplier;
        public final ForgeConfigSpec.DoubleValue rankBonusPerRank;
        public final ForgeConfigSpec.DoubleValue shippingCrateRate;
        public final ForgeConfigSpec.DoubleValue rankThresholdMultiplier;
        public final ForgeConfigSpec.BooleanValue lockGunSmithTables;
        public final ForgeConfigSpec.BooleanValue removeGunSmithTableRecipes;
        public final ForgeConfigSpec.BooleanValue convertOtherTableRecipes;
        public final ForgeConfigSpec.DoubleValue bountyPerKill;
        public final ForgeConfigSpec.BooleanValue grenadesBreakBlocks;
        public final ForgeConfigSpec.BooleanValue incendiaryPlacesFire;
        public final ForgeConfigSpec.BooleanValue elementsHitPlayers;
        public final ForgeConfigSpec.BooleanValue creativeBypassLock;
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> lockedBlocks;
        public final ForgeConfigSpec.BooleanValue onlyOwnerCanPackUp;
        public final ForgeConfigSpec.BooleanValue enemyNaturalSpawns;
        public final ForgeConfigSpec.DoubleValue enemyGunDamage;
        public final ForgeConfigSpec.DoubleValue enemyGunDropChance;
        public final ForgeConfigSpec.DoubleValue enemyBountyMultiplier;
        public final ForgeConfigSpec.IntValue hordeNightInterval;
        public final ForgeConfigSpec.IntValue hordeWaves;
        public final ForgeConfigSpec.DoubleValue waveSizeMultiplier;
        public final ForgeConfigSpec.DoubleValue waveRewardCash;
        public final ForgeConfigSpec.BooleanValue logEnemyShots;
        public final ForgeConfigSpec.BooleanValue giveManualOnJoin;
        public final ForgeConfigSpec.IntValue overlordFromDay;

        Common(ForgeConfigSpec.Builder b) {
            b.comment("Money, ranks and payouts").push("economy");
            startingBalance = b.comment("Money every player starts with (dollars).")
                    .defineInRange("startingBalance", 250.0D, 0.0D, 1.0E9D);
            sellMultiplier = b.comment("Global multiplier on every sell price. 2.0 = everything sells for double.")
                    .defineInRange("sellMultiplier", 1.0D, 0.0D, 1000.0D);
            rankBonusPerRank = b.comment("Extra sell bonus per rank. 0.05 = +5% at rank 1, +10% at rank 2, ...")
                    .defineInRange("rankBonusPerRank", 0.05D, 0.0D, 10.0D);
            shippingCrateRate = b.comment("Share of the price paid for items fed into a Shipping Crate (automation tax).")
                    .defineInRange("shippingCrateRate", 0.75D, 0.0D, 10.0D);
            rankThresholdMultiplier = b.comment("Multiplier on the lifetime earnings needed for each rank (5k / 40k / 200k / 1M).")
                    .defineInRange("rankThresholdMultiplier", 1.0D, 0.0D, 1000.0D);
            b.pop();

            b.comment("Timeless and Classics Zero integration").push("tacz");
            lockGunSmithTables = b.comment("Stop players from using TaCZ gun smith tables so guns and ammo must come from your factory.")
                    .define("lockGunSmithTables", true);
            removeGunSmithTableRecipes = b.comment("Remove the TaCZ Gun Smith Table recipes for everything Tycoon can make, so guns, ammo",
                            "and attachments only come from Tycoon recipes (crafting, Create, Mekanism, Tycoon machines and add-on mods).")
                    .define("removeGunSmithTableRecipes", true);
            convertOtherTableRecipes = b.comment("Gun Smith Table recipes for things Tycoon does not cover (for example guns from extra gun packs)",
                            "are turned into Arms Fabricator recipes with the same materials, so nothing becomes unobtainable.",
                            "Recipes that cannot be converted (more than 6 materials) stay on the table, and the table then stays usable.")
                    .define("convertOtherTableRecipes", true);
            creativeBypassLock = b.comment("Creative-mode players can still open locked gun smith tables.")
                    .define("creativeBypassLock", true);
            lockedBlocks = b.comment("Block ids that count as gun smith tables.")
                    .defineList("lockedBlocks",
                            List.of("tacz:gun_smith_table", "tacz:workbench_a", "tacz:workbench_b", "tacz:workbench_c"),
                            o -> o instanceof String);
            b.pop();

            b.comment("Gun enchantments").push("enchantments");
            bountyPerKill = b.comment("Dollars per hostile mob killed, per level of Bounty Hunter (bosses pay 20x).")
                    .defineInRange("bountyPerKill", 2.0D, 0.0D, 1.0E6D);
            b.pop();

            b.comment("Hand grenades").push("grenades");
            grenadesBreakBlocks = b.comment("Frag grenades break blocks like TNT. Off by default: they still hurt everything nearby.")
                    .define("grenadesBreakBlocks", false);
            incendiaryPlacesFire = b.comment("Incendiary grenades leave fire on the ground.")
                    .define("incendiaryPlacesFire", true);
            elementsHitPlayers = b.comment("Area effects of elemental guns and grenades (fire bursts, chain lightning, cryo",
                            "and shock grenades) also hit other players. The player you shoot is always affected.")
                    .define("elementsHitPlayers", false);
            b.pop();

            b.push("npc");
            onlyOwnerCanPackUp = b.comment("Only the player who hired an NPC (or a creative player) can pack it back into a contract.")
                    .define("onlyOwnerCanPackUp", true);
            b.pop();

            giveManualOnJoin = b.comment("Give every player a Tycoon Field Manual (the in-game guide) the first time they join.")
                    .define("giveManualOnJoin", true);

            b.comment("Armed undead and zombie waves").push("enemies");
            enemyNaturalSpawns = b.comment("Gunner zombies, soldiers, juggernauts, blaze troopers and frost raiders spawn at night like other monsters.",
                            "Off: they only come in waves (horde nights, War Horns, /tycoon wave).")
                    .define("naturalSpawns", true);
            enemyGunDamage = b.comment("Damage multiplier for bullets fired by enemies (TaCZ guns are tuned for players: 1.0 is brutal).")
                    .defineInRange("gunDamage", 0.4D, 0.0D, 10.0D);
            enemyGunDropChance = b.comment("Chance an enemy drops its gun when killed by a player (the Warlord: 8x).")
                    .defineInRange("gunDropChance", 0.05D, 0.0D, 1.0D);
            enemyBountyMultiplier = b.comment("Multiplier for the cash bounty paid for each armed undead you kill (0 = none).")
                    .defineInRange("bountyMultiplier", 1.0D, 0.0D, 1000.0D);
            hordeNightInterval = b.comment("Every Nth night is a horde night: waves come for every player in the Overworld at dusk. 0 = never.")
                    .defineInRange("hordeNightInterval", 7, 0, 1000);
            hordeWaves = b.comment("Waves in a horde night or War Horn horde; the last one brings a Warlord (3 waves or more).")
                    .defineInRange("hordeWaves", 5, 1, 20);
            waveSizeMultiplier = b.comment("Multiplier for the number of enemies in each wave.")
                    .defineInRange("waveSizeMultiplier", 1.0D, 0.1D, 10.0D);
            waveRewardCash = b.comment("Dollars per player for clearing a wave, times the wave number (wave 3 pays 3x).")
                    .defineInRange("waveRewardCash", 100.0D, 0.0D, 1.0E6D);
            overlordFromDay = b.comment("From this in-game day on, horde nights end with the Overlord instead of the Warlord",
                            "(hordes of 7+ waves always do). -1 = never.")
                    .defineInRange("overlordFromDay", 30, -1, 100000);
            logEnemyShots = b.comment("Log the first shot of each armed enemy (for testing).")
                    .define("logEnemyShots", false);
            b.pop();
        }
    }

    public static final class Client {
        public final ForgeConfigSpec.BooleanValue showBalanceHud;
        public final ForgeConfigSpec.EnumValue<HudCorner> hudCorner;
        public final ForgeConfigSpec.BooleanValue showPriceTooltips;

        Client(ForgeConfigSpec.Builder b) {
            b.push("hud");
            showBalanceHud = b.comment("Show your balance on screen.").define("showBalanceHud", true);
            hudCorner = b.comment("Where to draw the balance.").defineEnum("hudCorner", HudCorner.TOP_LEFT);
            showPriceTooltips = b.comment("Show 'Sells for $X' in item tooltips.").define("showPriceTooltips", true);
            b.pop();
        }
    }

    public enum HudCorner {
        TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT
    }
}
