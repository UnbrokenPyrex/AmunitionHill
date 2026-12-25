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
        public final ForgeConfigSpec.BooleanValue backpackAmmo;
        public final ForgeConfigSpec.BooleanValue removeGunSmithTableRecipes;
        public final ForgeConfigSpec.BooleanValue convertOtherTableRecipes;
        public final ForgeConfigSpec.DoubleValue bountyPerKill;
        public final ForgeConfigSpec.BooleanValue grenadesBreakBlocks;
        public final ForgeConfigSpec.BooleanValue incendiaryPlacesFire;
        public final ForgeConfigSpec.BooleanValue elementsHitPlayers;
        public final ForgeConfigSpec.DoubleValue vehicleFuelUse;
        public final ForgeConfigSpec.BooleanValue vehicleShellsBreakBlocks;
        public final ForgeConfigSpec.BooleanValue enemyVehicles;
        public final ForgeConfigSpec.IntValue enemyVehiclesFromNight;
        public final ForgeConfigSpec.BooleanValue finaleEnabled;
        public final ForgeConfigSpec.DoubleValue evacCost;
        public final ForgeConfigSpec.IntValue siegeWaves;
        public final ForgeConfigSpec.DoubleValue endlessRewardMultiplier;
        public final ForgeConfigSpec.BooleanValue creativeBypassLock;
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> lockedBlocks;
        public final ForgeConfigSpec.BooleanValue onlyOwnerCanPackUp;
        public final ForgeConfigSpec.BooleanValue enemyNaturalSpawns;
        public final ForgeConfigSpec.DoubleValue enemyGunDamage;
        public final ForgeConfigSpec.DoubleValue enemyGunDropChance;
        public final ForgeConfigSpec.DoubleValue enemyBountyMultiplier;
        public final ForgeConfigSpec.IntValue hordeNightInterval;
        public final ForgeConfigSpec.IntValue hordeWaves;
        public final ForgeConfigSpec.IntValue hordeStartWaves;
        public final ForgeConfigSpec.IntValue hordeWaveEvery;
        public final ForgeConfigSpec.DoubleValue hordeStartSize;
        public final ForgeConfigSpec.BooleanValue resetOtherModScaling;
        public final ForgeConfigSpec.IntValue hordeFirstNight;
        public final ForgeConfigSpec.DoubleValue aimTimeScale;
        public final ForgeConfigSpec.BooleanValue enemyTactics;
        public final ForgeConfigSpec.DoubleValue enemyCoverChance;
        public final ForgeConfigSpec.BooleanValue enemyFlanking;
        public final ForgeConfigSpec.BooleanValue enemyFlushGrenades;
        public final ForgeConfigSpec.IntValue armedUndeadFromDay;
        public final ForgeConfigSpec.IntValue armedUndeadRampDays;
        public final ForgeConfigSpec.DoubleValue enemyDayScale;
        public final ForgeConfigSpec.BooleanValue noSleepOnHordeNights;
        public final ForgeConfigSpec.DoubleValue waveSizeMultiplier;
        public final ForgeConfigSpec.DoubleValue waveRewardCash;
        public final ForgeConfigSpec.BooleanValue logEnemyShots;
        public final ForgeConfigSpec.BooleanValue giveManualOnJoin;
        // world events (worldevent/)
        public final ForgeConfigSpec.BooleanValue eventsEnabled;
        public final ForgeConfigSpec.IntValue eventsFirstDay;
        public final ForgeConfigSpec.IntValue eventsMinMinutes;
        public final ForgeConfigSpec.IntValue eventsMaxMinutes;
        public final ForgeConfigSpec.IntValue eventsMaxActive;
        public final ForgeConfigSpec.IntValue eventsLifetimeMinutes;
        public final ForgeConfigSpec.IntValue crashFromDay;
        public final ForgeConfigSpec.IntValue outbreakFromDay;
        public final ForgeConfigSpec.IntValue convoyFromDay;
        public final ForgeConfigSpec.IntValue bountyFromDay;
        public final ForgeConfigSpec.IntValue relayFromDay;
        public final ForgeConfigSpec.IntValue relayHoldSeconds;
        public final ForgeConfigSpec.IntValue demandGuns;
        public final ForgeConfigSpec.DoubleValue demandBonus;
        public final ForgeConfigSpec.DoubleValue eventRewardMultiplier;
        // base defence (defence/)
        public final ForgeConfigSpec.BooleanValue hordeBreaching;
        public final ForgeConfigSpec.BooleanValue supportEnabled;
        public final ForgeConfigSpec.BooleanValue supportHitsPlayers;
        public final ForgeConfigSpec.BooleanValue supportBreaksBlocks;
        public final ForgeConfigSpec.IntValue airstrikeBombs;
        public final ForgeConfigSpec.IntValue artilleryShells;
        public final ForgeConfigSpec.IntValue uavRadius;
        public final ForgeConfigSpec.IntValue uavSeconds;
        public final ForgeConfigSpec.IntValue supportCooldownSeconds;
        public final ForgeConfigSpec.BooleanValue fogNights;
        public final ForgeConfigSpec.DoubleValue fogChance;
        public final ForgeConfigSpec.IntValue fogFromDay;
        public final ForgeConfigSpec.IntValue fogWalkers;
        public final ForgeConfigSpec.BooleanValue flashlightLights;
        public final ForgeConfigSpec.BooleanValue masteryEnabled;
        public final ForgeConfigSpec.IntValue breachFromHorde;
        public final ForgeConfigSpec.DoubleValue breachMaxHardness;
        public final ForgeConfigSpec.IntValue breachTicksPerHardness;
        public final ForgeConfigSpec.DoubleValue barbedWireDamage;
        public final ForgeConfigSpec.BooleanValue minesTriggeredByPlayers;
        public final ForgeConfigSpec.IntValue spotlightEnergyPerTick;
        public final ForgeConfigSpec.IntValue overlordFromDay;
        public final ForgeConfigSpec.DoubleValue prestigeBonus;
        public final ForgeConfigSpec.DoubleValue prestigeCost;
        public final ForgeConfigSpec.IntValue blackMarketOffers;
        public final ForgeConfigSpec.IntValue ordersPerPlayer;
        public final ForgeConfigSpec.DoubleValue orderRewardMultiplier;
        public final ForgeConfigSpec.DoubleValue orderRerollCost;
        public final ForgeConfigSpec.DoubleValue companyCost;
        public final ForgeConfigSpec.BooleanValue membersCanWithdraw;
        public final ForgeConfigSpec.DoubleValue marketFee;
        public final ForgeConfigSpec.IntValue marketMaxListings;
        public final ForgeConfigSpec.DoubleValue turretRange;
        public final ForgeConfigSpec.IntValue turretEnergyPerShot;
        public final ForgeConfigSpec.DoubleValue turretDamage;
        public final ForgeConfigSpec.DoubleValue turretBountyRate;
        public final ForgeConfigSpec.DoubleValue legionBountyRate;
        public final ForgeConfigSpec.BooleanValue forceHardcore;
        public final ForgeConfigSpec.BooleanValue leaveHardcore;
        public final ForgeConfigSpec.BooleanValue newWorldsOnHard;
        public final ForgeConfigSpec.BooleanValue noReadyMadeTools;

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
            demandGuns = b.comment("Market demand: how many guns the Arms Dealer wants more of each day (0 turns it off).")
                    .defineInRange("demandGuns", 3, 0, 20);
            demandBonus = b.comment("Market demand: extra paid for a gun in demand that day. 0.5 = +50%.")
                    .defineInRange("demandBonus", 0.5D, 0.0D, 10.0D);
            rankThresholdMultiplier = b.comment("Multiplier on the lifetime earnings needed for each rank (5k / 40k / 200k / 1M).")
                    .defineInRange("rankThresholdMultiplier", 1.0D, 0.0D, 1000.0D);
            prestigeBonus = b.comment("Permanent extra sell bonus per prestige level (/tycoon prestige at the top rank). 0.10 = +10% each.")
                    .defineInRange("prestigeBonus", 0.10D, 0.0D, 10.0D);
            prestigeCost = b.comment("Cash needed for the first prestige (dollars); each further prestige needs that much more (1x, 2x, 3x...).")
                    .defineInRange("prestigeCost", 1_000_000.0D, 0.0D, 1.0E12D);
            blackMarketOffers = b.comment("How many rare offers the Shopkeeper's Black Market shows each in-game day.")
                    .defineInRange("blackMarketOffers", 6, 0, 54);
            b.pop();

            b.comment("Delivery orders (Order Board, /tycoon orders)").push("orders");
            ordersPerPlayer = b.comment("Orders each player has at a time (a Contractor License adds 2).")
                    .defineInRange("ordersPerPlayer", 3, 0, 7);
            orderRewardMultiplier = b.comment("Multiplier on the bonus an order pays on top of the normal sale price.")
                    .defineInRange("rewardMultiplier", 1.0D, 0.0D, 100.0D);
            orderRerollCost = b.comment("Dollars to replace your untouched orders with new ones, times (rank + 1).")
                    .defineInRange("rerollCost", 250.0D, 0.0D, 1.0E9D);
            b.pop();

            b.comment("Companies and the player market").push("business");
            companyCost = b.comment("Dollars to found a company (/tycoon company create).")
                    .defineInRange("companyCost", 5000.0D, 0.0D, 1.0E12D);
            membersCanWithdraw = b.comment("Company members (not just the owner) can take money out of the company account.")
                    .define("membersCanWithdraw", false);
            marketFee = b.comment("Share of a player-market sale kept as a fee (taken from the seller).")
                    .defineInRange("marketFee", 0.05D, 0.0D, 1.0D);
            marketMaxListings = b.comment("Listings each player can have on the market at once.")
                    .defineInRange("marketMaxListings", 18, 1, 450);
            b.pop();

            b.comment("Sentry Turrets").push("turrets");
            turretRange = b.comment("How far a Sentry Turret looks for hostile mobs (blocks).")
                    .defineInRange("range", 24.0D, 4.0D, 64.0D);
            turretEnergyPerShot = b.comment("FE a Sentry Turret uses per shot (0 = no power needed).")
                    .defineInRange("energyPerShot", 40, 0, 100000);
            turretDamage = b.comment("Damage multiplier for bullets fired by Sentry Turrets.")
                    .defineInRange("damage", 0.75D, 0.0D, 10.0D);
            turretBountyRate = b.comment("Share of an armed undead's bounty the turret's owner gets for a turret kill (a Defence License makes it 1.0).")
                    .defineInRange("bountyRate", 0.5D, 0.0D, 10.0D);
            legionBountyRate = b.comment("Share of an armed undead's bounty a Dusk Legion player gets when one of their shadows kills it.")
                    .defineInRange("legionBountyRate", 0.75D, 0.0D, 10.0D);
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
            backpackAmmo = b.comment("Ammo and ammo boxes kept in a backpack (any carried item with an inventory, such as a Sophisticated",
                            "Backpack, in the inventory, on the back in a Curios slot or worn as armour) and in Ammo Pouches (carried, or",
                            "inside a backpack) feed your gun: a reload takes the pockets first, then the rest straight out of the pouches",
                            "and backpacks, with nothing moved into your inventory. The gun HUD's reserve number counts them too.")
                    .define("backpackAmmo", true);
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

            b.push("vehicles");
            vehicleFuelUse = b.comment("How fast vehicles burn fuel (1.0 = normal; 0 = no fuel needed). A bucket of diesel, biodiesel,",
                            "gasoline or a Fuel Canister holds 1000.")
                    .defineInRange("fuelUse", 1.0D, 0.0D, 10.0D);
            vehicleShellsBreakBlocks = b.comment("Tank shells break blocks. Off by default so tanks can't level bases.")
                    .define("shellsBreakBlocks", false);
            enemyVehicles = b.comment("Zombie crews drive technicals, utility trucks, APCs and tanks on late horde nights.")
                    .define("enemyVehicles", true);
            enemyVehiclesFromNight = b.comment("The first night zombie vehicles can join a horde: technicals from this night, utility trucks",
                            "a week later, APCs two weeks later and a tank on the last wave three weeks later.")
                    .defineInRange("enemyVehiclesFromNight", 21, 1, 100000);
            b.pop();
            b.comment("Operation Last Stand: the Evac Beacon calls a final siege; hold the landing zone until dawn and a helicopter",
                    "flies you out (credits, a medal, then endless mode).").push("finale");
            finaleEnabled = b.comment("Whether the Evac Beacon can call the final siege.").define("enabled", true);
            evacCost = b.comment("Dollars the beacon's user pays to call the evac.").defineInRange("evacCost", 250000.0D, 0.0D, 1.0E12D);
            siegeWaves = b.comment("Waves in the final siege (a Warlord halfway, the Overlord last). Dawn ends it early.")
                    .defineInRange("siegeWaves", 10, 2, 30);
            endlessRewardMultiplier = b.comment("After the first evacuation, horde bounties are multiplied by this (endless mode).")
                    .defineInRange("endlessRewardMultiplier", 2.0D, 1.0D, 10.0D);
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
            armedUndeadFromDay = b.comment("No armed undead spawn naturally before this in-game day (day 0 is the first day).")
                    .defineInRange("armedUndeadFromDay", 0, 0, 100000);
            armedUndeadRampDays = b.comment("Over this many days after armedUndeadFromDay, natural armed undead grow from a quarter",
                            "of their usual numbers to all of them. 0 = all of them at once.")
                    .defineInRange("armedUndeadRampDays", 0, 0, 1000);
            enemyDayScale = b.comment("Multiplier for the day each kind first appears naturally (soldiers day 3, juggernauts day 8,",
                            "shock troopers 10, soul reapers 12, demolishers 15). 2.0 = twice as late.")
                    .defineInRange("enemyDayScale", 1.0D, 0.0D, 100.0D);
            enemyGunDamage = b.comment("Damage multiplier for bullets fired by enemies (TaCZ guns are tuned for players: 1.0 is brutal).")
                    .defineInRange("gunDamage", 0.4D, 0.0D, 10.0D);
            enemyGunDropChance = b.comment("Chance an enemy drops its gun when killed by a player (the Warlord: 8x).")
                    .defineInRange("gunDropChance", 0.05D, 0.0D, 1.0D);
            enemyBountyMultiplier = b.comment("Multiplier for the cash bounty paid for each armed undead you kill (0 = none).")
                    .defineInRange("bountyMultiplier", 1.0D, 0.0D, 1000.0D);
            hordeNightInterval = b.comment("Every Nth night is a horde night: waves come for every player in the Overworld at dusk. 0 = never.")
                    .defineInRange("hordeNightInterval", 7, 0, 1000);
            hordeWaves = b.comment("Waves in a horde night or War Horn horde; the last one brings a Warlord (3 waves or more;",
                            "on horde nights 4 or more).")
                    .defineInRange("hordeWaves", 5, 1, 20);
            aimTimeScale = b.comment("How long the armed undead aim before each burst (the red alert icon over them and the safety click), as a multiple",
                            "of each kind's own time. The aim locks with a flash and a chirp 0.4 s before the shot, and the burst",
                            "goes where you were at the lock: move or take cover to dodge it. 1.0 = normal, 2.0 = twice as long.")
                    .defineInRange("aimTimeScale", 1.0D, 0.25D, 4.0D);
            enemyTactics = b.comment("Squad tactics for the armed undead: they duck behind cover after a burst, reload there and peek out to",
                            "shoot; call nearby allies onto you; move up to where they last saw you and search. Off: they stand and fight.")
                    .define("tactics", true);
            enemyCoverChance = b.comment("Chance an armed undead looks for cover after each burst (soldiers and frost raiders; lighter kinds less,",
                            "juggernauts and bosses never). Horde waves take cover less: they keep pushing.")
                    .defineInRange("coverChance", 0.6D, 0.0D, 1.0D);
            enemyFlanking = b.comment("In a squad of three or more, about one in three (gunners, soldiers, blaze and shock troopers) calls out and",
                            "circles round to hit you from the side while the rest keep you busy.")
                    .define("flanking", true);
            enemyFlushGrenades = b.comment("Soldiers throw a frag grenade at the spot you ducked out of sight, if you hide from them for a few seconds.")
                    .define("flushGrenades", true);
            hordeFirstNight = b.comment("The night of the first horde (night 1 is the first night). After it, one every hordeNightInterval",
                            "nights. 0 = the same as hordeNightInterval.")
                    .defineInRange("hordeFirstNight", 0, 0, 100000);
            hordeStartWaves = b.comment("If above 0: the first horde night has this many waves and later ones add a wave (one every",
                            "hordeWaveEvery horde nights), up to hordeWaves. 0 = every horde night has hordeWaves waves.")
                    .defineInRange("hordeStartWaves", 2, 0, 20);
            hordeWaveEvery = b.comment("How many horde nights it takes to add a wave (with hordeStartWaves). 1 = one more every horde night.")
                    .defineInRange("hordeWaveEvery", 2, 1, 100);
            hordeStartSize = b.comment("Waves on the first horde night are this big (a share of full size); each later horde night adds",
                            "10% until they are full size. 1.0 = full size from the start.")
                    .defineInRange("hordeStartSize", 0.6D, 0.1D, 1.0D);
            resetOtherModScaling = b.comment("Take other mods' time-based stat bonuses (Improved Mobs and the like) off the armed undead,",
                            "so they follow this mod's horde curve: a little more health per horde night survived, and per wave.")
                    .define("resetOtherModScaling", true);
            noSleepOnHordeNights = b.comment("Players cannot sleep through a horde night (from dusk) or during a wave.")
                    .define("noSleepOnHordeNights", true);
            waveSizeMultiplier = b.comment("Multiplier for the number of enemies in each wave.")
                    .defineInRange("waveSizeMultiplier", 1.0D, 0.1D, 10.0D);
            waveRewardCash = b.comment("Dollars per player for clearing a wave, times the wave number (wave 3 pays 3x).")
                    .defineInRange("waveRewardCash", 100.0D, 0.0D, 1.0E6D);
            overlordFromDay = b.comment("From this in-game day on, horde nights end with the Overlord instead of the Warlord",
                            "(hordes of 7+ waves always do). -1 = never.")
                    .defineInRange("overlordFromDay", 55, -1, 100000);
            logEnemyShots = b.comment("Log the first shot of each armed enemy (for testing).")
                    .define("logEnemyShots", false);
            b.pop();

            b.comment("World events between horde nights: supply drops, outbreaks and zombie convoys (helicopter crashes are a rare structure).",
                    "Each is announced on the radio, marked on the HUD and listed by the Field Radio. When one is over, the blocks it changed are put back.").push("worldEvents");
            eventsEnabled = b.comment("Whether world events happen.").define("enabled", true);
            eventsFirstDay = b.comment("No world events before this in-game day (day 0 is the first day).")
                    .defineInRange("firstDay", 1, 0, 100000);
            eventsMinMinutes = b.comment("Shortest real-time gap between two events, in minutes.").defineInRange("minMinutes", 14, 1, 1440);
            eventsMaxMinutes = b.comment("Longest real-time gap between two events, in minutes.").defineInRange("maxMinutes", 24, 1, 1440);
            eventsMaxActive = b.comment("At most this many events at once.").defineInRange("maxActive", 2, 1, 10);
            eventsLifetimeMinutes = b.comment("Minutes an event stays open before it is called off (its crate and marks are then taken away).")
                    .defineInRange("lifetimeMinutes", 20, 2, 1440);
            crashFromDay = b.comment("Unused: helicopter crashes are now a rare structure, not a world event.").defineInRange("crashFromDay", 3, 0, 100000);
            outbreakFromDay = b.comment("First day an outbreak (a zombie nest) can start.").defineInRange("outbreakFromDay", 5, 0, 100000);
            convoyFromDay = b.comment("First day a zombie convoy (zombie-crewed vehicles guarding cargo) can turn up.")
                    .defineInRange("convoyFromDay", 10, 0, 100000);
            bountyFromDay = b.comment("First day a bounty target (a named commander of the armed undead with his guard) can turn up.")
                    .defineInRange("bountyFromDay", 7, 0, 100000);
            relayFromDay = b.comment("First day a radio relay can come down for you to hold.").defineInRange("relayFromDay", 3, 0, 100000);
            relayHoldSeconds = b.comment("How long a relay must be held (someone within 7 blocks of it) to finish its uplink.")
                    .defineInRange("relayHoldSeconds", 90, 10, 1200);
            eventRewardMultiplier = b.comment("Multiplier for the cash an event pays out (0 = loot only).")
                    .defineInRange("rewardMultiplier", 1.0D, 0.0D, 100.0D);
            b.pop();

            b.comment("Base defence: wire, sandbags, mines, spotlights, barricades, and horde zombies that break down doors.")
                    .push("defence");
            hordeBreaching = b.comment("On horde nights, armed undead that cannot reach you beat down doors in their way. They never",
                            "break any other block.")
                    .define("hordeBreaching", true);
            breachFromHorde = b.comment("The first horde night on which they break doors (1 = the first one).")
                    .defineInRange("breachFromHorde", 2, 1, 1000);
            breachMaxHardness = b.comment("They only break doors at most this hard (wooden doors 3, iron doors 5). Doors in",
                            "#tacztycoon:horde_proof (iron doors, the Steel Gate) are never broken; #tacztycoon:horde_tough doors take",
                            "four times as long.")
                    .defineInRange("breachMaxHardness", 3.0D, 0.0D, 100.0D);
            breachTicksPerHardness = b.comment("Ticks one zombie needs per point of hardness (a wooden door: 3 x this). Heavy kinds take half.")
                    .defineInRange("breachTicksPerHardness", 60, 5, 2000);
            barbedWireDamage = b.comment("Damage barbed wire does to hostile mobs caught in it, every second.")
                    .defineInRange("barbedWireDamage", 1.5D, 0.0D, 100.0D);
            minesTriggeredByPlayers = b.comment("Whether players set off landmines (claymores only ever watch for hostile mobs).")
                    .define("minesTriggeredByPlayers", false);
            spotlightEnergyPerTick = b.comment("FE a spotlight uses per tick while it is lit (at night and during waves). 0 = free.")
                    .defineInRange("spotlightEnergyPerTick", 8, 0, 100000);
            b.pop();

            b.comment("Fire support: airstrikes, artillery, UAV recon and supply drops, bought from the Shopkeeper and called in",
                    "with a smoke marker (or the UAV Uplink).").push("fireSupport");
            supportEnabled = b.comment("Whether fire support can be called in.").define("enabled", true);
            supportHitsPlayers = b.comment("Whether bombs and shells hurt players (the caller too). Off: only mobs are hit.")
                    .define("hitsPlayers", false);
            supportBreaksBlocks = b.comment("Whether bombs and shells break blocks.").define("breaksBlocks", false);
            airstrikeBombs = b.comment("Bombs one airstrike drops along its run.").defineInRange("airstrikeBombs", 6, 1, 20);
            artilleryShells = b.comment("Shells one artillery barrage fires.").defineInRange("artilleryShells", 12, 1, 40);
            uavRadius = b.comment("Blocks around you the UAV marks hostiles in.").defineInRange("uavRadius", 96, 16, 256);
            uavSeconds = b.comment("Seconds the UAV keeps them marked.").defineInRange("uavSeconds", 30, 5, 600);
            supportCooldownSeconds = b.comment("Seconds before the same player can call in another strike (UAV and supply drops",
                            "have their own, shorter, cooldown).")
                    .defineInRange("cooldownSeconds", 45, 0, 3600);
            b.pop();

            b.comment("Night operations: tactical flashlights and Dead Fog nights.").push("nightOps");
            flashlightLights = b.comment("Whether a switched-on Tactical Flashlight really lights up what it points at.")
                    .define("flashlightLights", true);
            fogNights = b.comment("Whether Dead Fog nights happen: a thick fog rolls in and the dead walk in it.").define("fogNights", true);
            fogChance = b.comment("Chance that a night (not a horde night) is a Dead Fog night.").defineInRange("fogChance", 0.12D, 0.0D, 1.0D);
            fogFromDay = b.comment("First day a Dead Fog can roll in.").defineInRange("fogFromDay", 3, 0, 100000);
            fogWalkers = b.comment("Most extra zombies a Dead Fog keeps walking around each player.").defineInRange("fogWalkers", 8, 0, 64);
            b.pop();

            b.comment("Weapon mastery: guns count their kills and earn Bronze, Silver, Gold and Diamond mastery.").push("mastery");
            masteryEnabled = b.comment("Whether guns count kills and show their mastery.").define("enabled", true);
            b.pop();

            b.comment("Hardcore or not, for modpacks").push("hardcore");
            forceHardcore = b.comment("New worlds can only be created in Hardcore. Worlds that are not Hardcore (older saves,",
                            "servers without hardcore=true) play by the same rules: difficulty is locked to Hard and a",
                            "player who dies becomes a spectator.")
                    .define("forceHardcore", false);
            leaveHardcore = b.comment("Worlds made in Hardcore become ordinary Survival worlds when they next start (for packs that",
                            "were hardcore once): death is no longer final, the difficulty stays as it was, and a player left a",
                            "spectator by a Hardcore death comes back in Survival at the world spawn (once). Ignored while",
                            "forceHardcore is on.")
                    .define("leaveHardcore", false);
            newWorldsOnHard = b.comment("The Create New World screen starts on Survival with the difficulty on Hard (both can still be",
                            "changed there).")
                    .define("newWorldsOnHard", false);
            noReadyMadeTools = b.comment("Villagers and wandering traders never sell pickaxes, axes, shovels, hoes or swords, and mobs",
                            "never drop them (for packs where every tool is built, for example with Tinkers' Construct).")
                    .define("noReadyMadeTools", false);
            b.pop();
        }
    }

    public static final class Client {
        public final ForgeConfigSpec.BooleanValue showBalanceHud;
        public final ForgeConfigSpec.EnumValue<HudCorner> hudCorner;
        public final ForgeConfigSpec.BooleanValue showPriceTooltips;
        public final ForgeConfigSpec.BooleanValue hordeCountdown;
        public final ForgeConfigSpec.BooleanValue loadingTips;
        public final ForgeConfigSpec.BooleanValue hordeMusic;
        public final ForgeConfigSpec.BooleanValue hordeSky;
        public final ForgeConfigSpec.ConfigValue<String> trackedQuest;
        public final ForgeConfigSpec.BooleanValue questTracker;
        public final ForgeConfigSpec.BooleanValue eventMarker;
        public final ForgeConfigSpec.BooleanValue hitDirection;
        public final ForgeConfigSpec.BooleanValue lowHealthEffect;
        public final ForgeConfigSpec.BooleanValue pings;
        public final ForgeConfigSpec.BooleanValue fixKeyConflicts;
        public final ForgeConfigSpec.ConfigValue<java.util.List<? extends String>> movableKeys;

        Client(ForgeConfigSpec.Builder b) {
            b.push("hud");
            showBalanceHud = b.comment("Show your balance on screen.").define("showBalanceHud", true);
            hudCorner = b.comment("Where to draw the balance.").defineEnum("hudCorner", HudCorner.TOP_LEFT);
            showPriceTooltips = b.comment("Show 'Sells for $X' in item tooltips.").define("showPriceTooltips", true);
            hordeCountdown = b.comment("On a horde day, show the time left until dusk at the top of the screen.").define("hordeCountdown", true);
            loadingTips = b.comment("Show a tip on loading, connecting and death screens.").define("loadingTips", true);
            eventMarker = b.comment("Show the way to the nearest (or tracked) world event at the top of the screen.")
                    .define("eventMarker", true);
            b.pop();
            b.push("combat");
            hitDirection = b.comment("Red marks around the crosshair show which way the hit you just took came from.")
                    .define("hitDirection", true);
            lowHealthEffect = b.comment("Below 3 hearts: a red pulse at the edges of the screen and a heartbeat.").define("lowHealthEffect", true);
            pings = b.comment("Show your teammates' pings (the Ping key, mouse button 4 by default) in the world.").define("pings", true);
            b.pop();
            b.push("hordeNight");
            hordeMusic = b.comment("Play the horde-night music during a horde night (the Music volume slider sets its volume;",
                    "a resource pack can replace assets/tacztycoon/sounds/music/horde_night.ogg).").define("hordeMusic", true);
            hordeSky = b.comment("Red sky, fog and a blood moon on horde nights.").define("hordeSky", true);
            b.pop();
            b.push("quests");
            questTracker = b.comment("Show the quest you pinned in the quest book (U) at the side of the screen.").define("tracker", true);
            trackedQuest = b.comment("The pinned quest (set from the quest book).").define("trackedQuest", "");
            b.pop();
            b.push("keys");
            fixKeyConflicts = b.comment("On start, move a key binding from the list below off any key it shares with a vanilla, TaCZ, TaCZ Tycoon or",
                            "Dusk Legion key (say Essential's emote wheel on R, which is Reload), to the first free key. Each binding is moved",
                            "once: put it back yourself and it stays where you put it.")
                    .define("fixKeyConflicts", true);
            movableKeys = b.comment("Key bindings (their names, or the start of their names) that are on all the time and may be moved.")
                    .defineListAllowEmpty(java.util.List.of("movableKeys"), () -> java.util.List.of("keybind.name.", "key.toastcontrol.",
                                    "key.special_ability", "key.hide_icons", "simplemagnets.", "supplementaries.keybind.quiver",
                                    "key.disable_voice_chat", "rechiseled.", "key.dungeonconfig.", "key.trade_cycling."),
                            o -> o instanceof String);
            b.pop();
        }
    }

    public enum HudCorner {
        TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT
    }
}
