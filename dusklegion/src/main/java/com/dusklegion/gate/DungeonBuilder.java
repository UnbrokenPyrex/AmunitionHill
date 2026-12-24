package com.dusklegion.gate;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Builds a gate's dungeon in the dungeon dimension: a winding run of rooms on a grid, joined by corridors, built in the
 * gate's own stone (pale stone brick, amber sandstone, crimson nether brick, violet purpur, black blackstone), lit, with
 * pillars and a little decay, and the master's hall at the end. Built once, the first time someone steps through.
 */
public final class DungeonBuilder {
    private static final int CELL = 26;

    private DungeonBuilder() {
    }

    private record Theme(BlockState[] floor, BlockState[] wall, BlockState pillar, BlockState light, BlockState floorLight, BlockState seal,
                         BlockState[] deco, boolean webs, BlockState liquid, BlockState cover, BlockState[] accent) {
    }

    private static BlockState[] s(Block... b) {
        BlockState[] out = new BlockState[b.length];
        for (int i = 0; i < b.length; i++) {
            out[i] = b[i].defaultBlockState();
        }
        return out;
    }

    /** What a gate is built of: its kind's own stone, lights and clutter. */
    private static Theme theme(Dungeon d) {
        return theme(d.type);
    }

    private static Theme theme(GateType t) {
        GateType.Palette p = t.palette();
        return new Theme(p.floor(), p.wall(), p.pillar(), p.light(), p.floorLight(), Blocks.IRON_BARS.defaultBlockState(), p.deco(), p.webs(),
                p.liquid(), p.cover(), p.accent());
    }

    public static BlockState seal(GateTier t) {
        return Blocks.IRON_BARS.defaultBlockState();
    }

    /** Mana crystal clusters grown by the last dungeon built (for the server test). */
    public static int lastCrystals;

    /** Lay the dungeon out and build it. */
    public static void build(ServerLevel level, Dungeon d) {
        lastCrystals = 0;
        RandomSource r = RandomSource.create(d.seed);
        Theme th = theme(d);
        int n = d.tier.rooms + 2;
        List<int[]> cells = path(n, r);
        BlockPos o = d.origin;
        d.rooms.clear();
        for (int i = 0; i < n; i++) {
            Dungeon.Room room = new Dungeon.Room();
            int hx, hz, h;
            if (i == 0) {
                hx = 4;
                hz = 4;
                h = 5;
                room.start = true;
            } else if (i == n - 1) {
                hx = 11;
                hz = 11;
                h = 13;
                room.master = true;
            } else {
                hx = 6 + r.nextInt(3);
                hz = 6 + r.nextInt(3);
                h = 8;
            }
            int cx = o.getX() + cells.get(i)[0] * CELL, cz = o.getZ() + cells.get(i)[1] * CELL;
            room.minX = cx - hx;
            room.maxX = cx + hx;
            room.minZ = cz - hz;
            room.maxZ = cz + hz;
            room.floorY = o.getY();
            room.height = h;
            carve(level, room, th, r);
            d.rooms.add(room);
        }
        for (int i = 0; i + 1 < n; i++) {
            corridor(level, d.rooms.get(i), d.rooms.get(i + 1), cells.get(i), cells.get(i + 1), th, d.tier);
        }
        for (Dungeon.Room room : d.rooms) {
            decorate(level, room, th, r);
        }
        // the master's hall: a round arena with a ring of pillars, braziers, and a throne across from the way in
        int[] last = cells.get(n - 1), prev = cells.get(n - 2);
        arena(level, d.rooms.get(n - 1), th, d.tier, r, last[0] - prev[0], last[1] - prev[1]);
        // the hall before the master's is always a sanctuary: a last rest
        Dungeon.Room ante = d.rooms.get(n - 2);
        if (n > 3) {
            ante.kind = Dungeon.Room.SANCTUARY;
            ante.state = 2;
            sanctuary(level, ante, th, d.tier);
        }
        assignHalls(level, d, r);
        sideRooms(level, d, cells, th, r);
        // every plain fight hall takes its gate's own shape: halls of many plans, caverns, islands over a drop, flooded floors
        for (Dungeon.Room room : d.rooms) {
            if (plainFight(room)) {
                layout(level, d, room, th, RandomSource.create(d.seed ^ ((long) room.minX * 31L + room.minZ)));
            }
            if (!room.start) {
                dressKind(level, d, room, th, RandomSource.create(d.seed * 7L + room.minX - room.minZ));
            }
        }
        // arrive in the middle of the first room, facing the way on
        Dungeon.Room s = d.rooms.get(0);
        int dx = cells.get(1)[0] - cells.get(0)[0], dz = cells.get(1)[1] - cells.get(0)[1];
        BlockPos c = s.centre();
        d.entry = c.offset(dx, 0, dz);
        d.entryYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        d.built = true;
    }

    /**
     * Not every hall is a plain fight: a lieutenant guards one (never the first), a quiet shrine waits in another, and
     * behind a third a vault opens once its dead are gone.
     */
    private static void assignHalls(ServerLevel level, Dungeon d, RandomSource r) {
        List<Integer> halls = new ArrayList<>();
        for (int i = 1; i < d.rooms.size() - 1; i++) {
            if (d.rooms.get(i).kind == Dungeon.Room.NORMAL) {
                halls.add(i);
            }
        }
        if (halls.size() < 2) {
            return;
        }
        // the lieutenant: anywhere but the first hall
        if (r.nextFloat() < (d.tier.ordinal() >= 2 ? 1.0F : 0.75F)) {
            int i = halls.get(1 + r.nextInt(halls.size() - 1));
            d.rooms.get(i).kind = Dungeon.Room.LIEUTENANT;
            halls.remove((Integer) i);
        }
        // the long dungeons (Crimson and up) always keep a shrine; the shorter ones most of the time
        // (not the first hall either: a gate opens with a fight)
        List<Integer> later = new ArrayList<>(halls);
        later.remove((Integer) 1);
        if (!later.isEmpty() && (d.tier.rooms >= 6 || r.nextFloat() < 0.65F)) {
            int i = later.get(r.nextInt(later.size()));
            halls.remove((Integer) i);
            Dungeon.Room room = d.rooms.get(i);
            room.kind = Dungeon.Room.SHRINE;
            room.state = 2; // nothing to fight here
            shrine(level, room);
        }
        if (!halls.isEmpty() && r.nextFloat() < 0.5F) {
            d.rooms.get(halls.remove(r.nextInt(halls.size()))).kind = Dungeon.Room.VAULT;
        }
        // a gallery of stone knights that move while no one looks; a hall whose floor is written with runes that burn
        if (!halls.isEmpty() && r.nextFloat() < (d.tier.ordinal() >= 1 ? 0.6F : 0.4F)) {
            convert(level, d, d.rooms.get(halls.remove(r.nextInt(halls.size()))), Dungeon.Room.WATCHERS);
        }
        if (!halls.isEmpty() && r.nextFloat() < 0.6F) {
            convert(level, d, d.rooms.get(halls.remove(r.nextInt(halls.size()))), Dungeon.Room.RUNES);
        }
        // the trials that are not a brawl: blades to cross, a line to hold, archers above cover, four seals in order
        // (never the first hall: a gate opens with a plain fight)
        halls.remove((Integer) 1);
        // (in a different order every gate, so each one has its own few)
        List<int[]> trials = new ArrayList<>(List.of(new int[]{Dungeon.Room.BALCONY, 80}, new int[]{Dungeon.Room.GAUNTLET, 70},
                new int[]{Dungeon.Room.SEALS, 65}, new int[]{Dungeon.Room.HOLD, 60}, new int[]{Dungeon.Room.PYRE, 60},
                new int[]{Dungeon.Room.MIRROR, 55}, new int[]{Dungeon.Room.LIGHTLESS, 55}));
        java.util.Collections.shuffle(trials, new java.util.Random(d.seed));
        for (int k = 0; k < trials.size() && !halls.isEmpty(); k++) {
            if (r.nextInt(100) < trials.get(k)[1]) {
                convert(level, d, d.rooms.get(halls.remove(r.nextInt(halls.size()))), trials.get(k)[0]);
            }
        }
    }

    /** The kinds of hall a plain fight hall can be made into. */
    public static boolean convertible(int kind) {
        return kind == Dungeon.Room.WATCHERS || kind == Dungeon.Room.RUNES || kind == Dungeon.Room.GAUNTLET || kind == Dungeon.Room.HOLD
                || kind == Dungeon.Room.BALCONY || kind == Dungeon.Room.SEALS || kind == Dungeon.Room.PYRE || kind == Dungeon.Room.MIRROR
                || kind == Dungeon.Room.LIGHTLESS;
    }

    /**
     * Rooms off the main way: treasure rooms (some guarded) and sanctuaries, each at the end of a short corridor from a
     * hall, in a cell of the grid the way does not use. More of them the deeper the gate.
     */
    private static void sideRooms(ServerLevel level, Dungeon d, List<int[]> cells, Theme th, RandomSource r) {
        Set<Long> used = new HashSet<>();
        for (int[] c : cells) {
            used.add(key(c[0], c[1]));
        }
        int want = 2 + d.tier.ordinal();
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        BlockPos o = d.origin;
        int made = 0;
        for (int attempt = 0; attempt < 40 && made < want; attempt++) {
            int i = 1 + r.nextInt(cells.size() - 2);
            Dungeon.Room parent = d.rooms.get(i);
            if (parent.master || parent.kind == Dungeon.Room.SHRINE) {
                continue;
            }
            int[] dd = dirs[r.nextInt(4)];
            int[] c = {cells.get(i)[0] + dd[0], cells.get(i)[1] + dd[1]};
            if (!used.add(key(c[0], c[1]))) {
                continue;
            }
            Dungeon.Room room = new Dungeon.Room();
            room.side = true;
            boolean sanctuary = made % 3 == 1;
            int hx = sanctuary ? 4 : 4 + r.nextInt(2), hz = sanctuary ? 4 : 4 + r.nextInt(2);
            int cx = o.getX() + c[0] * CELL, cz = o.getZ() + c[1] * CELL;
            room.minX = cx - hx;
            room.maxX = cx + hx;
            room.minZ = cz - hz;
            room.maxZ = cz + hz;
            room.floorY = o.getY();
            room.height = 5;
            carve(level, room, th, r);
            d.rooms.add(room);
            corridor(level, parent, room, cells.get(i), c, th, d.tier);
            if (sanctuary) {
                room.kind = Dungeon.Room.SANCTUARY;
                room.state = 2;
                sanctuary(level, room, th, d.tier);
            } else {
                room.kind = Dungeon.Room.TREASURE;
                // a third of them are guarded: a small fight first
                room.state = r.nextInt(3) == 0 ? 0 : 2;
                treasure(level, d, room, th, r);
            }
            made++;
        }
    }

    /** A sanctuary: a fire to rest by, light, bedrolls, and a barrel with a little to see you on. */
    private static void sanctuary(ServerLevel level, Dungeon.Room rm, Theme th, GateTier tier) {
        BlockPos c = rm.centre();
        int y0 = rm.floorY;
        boolean dark = tier == GateTier.VIOLET || tier == GateTier.BLACK;
        set(level, c.getX(), y0 + 1, c.getZ(), (dark ? Blocks.SOUL_CAMPFIRE : Blocks.CAMPFIRE).defaultBlockState());
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4.0D;
            set(level, c.getX() + (int) Math.round(Math.cos(a) * 2.0D), y0, c.getZ() + (int) Math.round(Math.sin(a) * 2.0D), th.floorLight());
        }
        BlockState carpet = (dark ? Blocks.PURPLE_CARPET : Blocks.RED_CARPET).defaultBlockState();
        for (int a = -1; a <= 1; a += 2) {
            for (int t = -1; t <= 1; t++) {
                set(level, c.getX() + a * 3, y0 + 1, c.getZ() + t, carpet);
            }
        }
        for (int x : new int[]{rm.minX + 1, rm.maxX - 1}) {
            for (int z : new int[]{rm.minZ + 1, rm.maxZ - 1}) {
                set(level, x, y0 + 1, z, Blocks.LANTERN.defaultBlockState());
            }
        }
        cache(level, c.getX() + 1, y0 + 1, c.getZ() - 3, tier, 3);
    }

    /** A treasure room: chests of the gate's riches, a scatter of gold, sometimes a pot or two. */
    private static void treasure(ServerLevel level, Dungeon d, Dungeon.Room rm, Theme th, RandomSource r) {
        BlockPos c = rm.centre();
        int y0 = rm.floorY;
        set(level, c.getX(), y0, c.getZ(), th.floorLight());
        // lit corners, so the gold shows from the door
        for (int[] k : new int[][]{{rm.minX + 1, rm.minZ + 1}, {rm.maxX - 1, rm.minZ + 1}, {rm.minX + 1, rm.maxZ - 1}, {rm.maxX - 1, rm.maxZ - 1}}) {
            set(level, k[0], y0, k[1], th.floorLight());
            set(level, k[0], y0 + 1, k[1], (d.tier.ordinal() >= 3 ? Blocks.SOUL_LANTERN : Blocks.LANTERN).defaultBlockState());
        }
        int chests = 2 + (d.tier.ordinal() >= 2 ? 1 : 0);
        for (int k = 0; k < chests; k++) {
            int x = c.getX() - 2 + k * 2, z = rm.minZ + 1;
            cache(level, x, y0 + 1, z, d.tier, 2);
        }
        for (int k = 0; k < 5; k++) {
            int x = rm.minX + 1 + r.nextInt(rm.maxX - rm.minX - 1), z = rm.minZ + 2 + r.nextInt(rm.maxZ - rm.minZ - 2);
            if (Math.abs(x - c.getX()) + Math.abs(z - c.getZ()) > 1 && !nearDoor(rm, new BlockPos(x, y0 + 1, z))) {
                set(level, x, y0 + 1, z, (d.tier.ordinal() >= 3 ? Blocks.GILDED_BLACKSTONE : Blocks.GOLD_BLOCK).defaultBlockState());
            }
        }
    }

    /** A container of the gate's loot. Size 0: a corridor cache; 1: a hall's spoils; 2: a treasure room's chest; 3: a sanctuary's barrel. */
    static void cache(ServerLevel level, int x, int y, int z, GateTier tier, int size) {
        BlockPos p = new BlockPos(x, y, z);
        BlockState st = size == 2 ? Blocks.CHEST.defaultBlockState() : Blocks.BARREL.defaultBlockState()
                .setValue(net.minecraft.world.level.block.BarrelBlock.FACING, net.minecraft.core.Direction.UP);
        level.setBlock(p, st, 2 | 16);
        if (level.getBlockEntity(p) instanceof net.minecraft.world.Container box) {
            GateLoot.fill(level, box, tier, level.random, size);
        }
    }

    /** Make a plain fight hall a gallery of Watchers (their plinths) or a rune hall (runes set in its floor). */
    public static void convert(ServerLevel level, Dungeon d, Dungeon.Room room, int kind) {
        if (d.built) {
            flatten(level, d, room); // a hall already given its gate's shape is levelled first: a trial needs a plain floor
        }
        room.kind = kind;
        if (kind == Dungeon.Room.WATCHERS) {
            for (BlockPos p : plinths(room)) {
                set(level, p.getX(), room.floorY, p.getZ(), theme(d).pillar());
            }
        } else if (kind == Dungeon.Room.RUNES) {
            BlockState rune = rune(d.tier);
            for (int x = room.minX + 1; x < room.maxX; x += 3) {
                for (int z = room.minZ + 1; z < room.maxZ; z += 3) {
                    set(level, x, room.floorY, z, rune);
                }
            }
            BlockPos c = room.centre();
            set(level, c.getX(), room.floorY, c.getZ(), theme(d).floorLight());
        } else if (kind == Dungeon.Room.GAUNTLET) {
            // the blade lines are cut into the floor: two rows dark, two rows bare, across the hall
            Theme th = theme(d);
            boolean alongX = (room.maxX - room.minX) >= (room.maxZ - room.minZ);
            int lo = alongX ? room.minX : room.minZ, hi = alongX ? room.maxX : room.maxZ;
            for (int u = lo + 1; u <= hi - 1; u++) {
                if (((u - lo - 1) / 2) % 2 != 0) {
                    continue;
                }
                for (int v = alongX ? room.minZ : room.minX; v <= (alongX ? room.maxZ : room.maxX); v++) {
                    set(level, alongX ? u : v, room.floorY, alongX ? v : u, th.pillar());
                }
            }
        } else if (kind == Dungeon.Room.HOLD) {
            // a seal-stone in the middle, sandbag walls round it with gaps, and the floor marked where they come from
            BlockPos c = room.centre();
            set(level, c.getX(), room.floorY + 1, c.getZ(), Blocks.LODESTONE.defaultBlockState());
            net.minecraft.world.level.block.Block sb = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(
                    new net.minecraft.resources.ResourceLocation("tacztycoon", "sandbags"));
            BlockState bag = sb != null && sb != Blocks.AIR ? sb.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
            for (int a = -3; a <= 3; a++) {
                if (Math.abs(a) <= 1) {
                    continue;
                }
                for (int[] w : new int[][]{{a, -3}, {a, 3}, {-3, a}, {3, a}}) {
                    set(level, c.getX() + w[0], room.floorY + 1, c.getZ() + w[1], bag);
                }
            }
        } else if (kind == Dungeon.Room.BALCONY) {
            balconies(level, d, room);
        } else if (kind == Dungeon.Room.SEALS) {
            // four seal-stones on pillars round the middle, each with a step-stone in front of it toward the middle
            for (BlockPos p : sealPillars(room)) {
                set(level, p.getX(), room.floorY + 1, p.getZ(), theme(d).pillar());
                set(level, p.getX(), room.floorY + 2, p.getZ(), Blocks.REDSTONE_LAMP.defaultBlockState());
            }
            for (BlockPos p : sealSteps(room)) {
                set(level, p.getX(), room.floorY, p.getZ(), theme(d).floorLight());
            }
        } else if (kind == Dungeon.Room.PYRE) {
            // the pyre in the middle (a raised hearth, its fire, candles round it) that the dead come to put out
            BlockPos c = room.centre();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    set(level, c.getX() + dx, room.floorY, c.getZ() + dz, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
                }
            }
            set(level, c.getX(), room.floorY + 1, c.getZ(), (d.tier.ordinal() >= 3 ? Blocks.SOUL_CAMPFIRE : Blocks.CAMPFIRE).defaultBlockState());
            for (int[] o : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) {
                set(level, c.getX() + o[0], room.floorY + 1, c.getZ() + o[1], Blocks.CANDLE.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3).setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
            }
        } else if (kind == Dungeon.Room.MIRROR) {
            // a floor of black glass and crying stone: what fights you here is your own legion, as the gate sees it
            for (int x = room.minX + 1; x < room.maxX; x++) {
                for (int z = room.minZ + 1; z < room.maxZ; z++) {
                    if ((x + z) % 3 == 0) {
                        set(level, x, room.floorY, z, ((x ^ z) & 4) == 0 ? Blocks.CRYING_OBSIDIAN.defaultBlockState() : Blocks.TINTED_GLASS.defaultBlockState());
                    }
                }
            }
        } else if (kind == Dungeon.Room.LIGHTLESS) {
            // four cold braziers in the corners: kindle them (stand by one) to bring the light back
            for (BlockPos p : braziers(room)) {
                set(level, p.getX(), room.floorY, p.getZ(), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
                set(level, p.getX(), room.floorY + 1, p.getZ(), Blocks.CAMPFIRE.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.CampfireBlock.LIT, false));
            }
        }
    }

    /** The four braziers of a lightless hall (toward its corners). */
    public static List<BlockPos> braziers(Dungeon.Room room) {
        BlockPos c = room.centre();
        int ax = Math.max(2, (room.maxX - room.minX) / 2 - 2), az = Math.max(2, (room.maxZ - room.minZ) / 2 - 2);
        return List.of(new BlockPos(c.getX() - ax, room.floorY, c.getZ() - az), new BlockPos(c.getX() + ax, room.floorY, c.getZ() - az),
                new BlockPos(c.getX() - ax, room.floorY, c.getZ() + az), new BlockPos(c.getX() + ax, room.floorY, c.getZ() + az));
    }

    /** The four seal pillars of a hall of seals (corners of a square round the middle). */
    public static List<BlockPos> sealPillars(Dungeon.Room room) {
        BlockPos c = room.centre();
        return List.of(c.offset(-4, 0, -4), c.offset(4, 0, -4), c.offset(4, 0, 4), c.offset(-4, 0, 4));
    }

    /** The step-stone in front of each seal pillar (one block in toward the middle). */
    public static List<BlockPos> sealSteps(Dungeon.Room room) {
        BlockPos c = room.centre();
        return List.of(c.offset(-3, 0, -3), c.offset(3, 0, -3), c.offset(3, 0, 3), c.offset(-3, 0, 3));
    }

    /** Is the long side of the room along X (the gauntlet's rows and the balconies follow it)? */
    public static boolean alongX(Dungeon.Room room) {
        return (room.maxX - room.minX) >= (room.maxZ - room.minZ);
    }

    /** Walkways four up along both long walls, railed, with a ladder up at one end each; low cover on the floor. */
    private static void balconies(ServerLevel level, Dungeon d, Dungeon.Room room) {
        Theme th = theme(d);
        int y = room.floorY + 4;
        boolean ax = alongX(room);
        BlockState rail = (d.tier.ordinal() >= 3 ? Blocks.POLISHED_BLACKSTONE_WALL : Blocks.STONE_BRICK_WALL).defaultBlockState();
        int lo = ax ? room.minX : room.minZ, hi = ax ? room.maxX : room.maxZ;
        int sideLo = ax ? room.minZ : room.minX, sideHi = ax ? room.maxZ : room.maxX;
        for (int u = lo; u <= hi; u++) {
            for (int[] band : new int[][]{{sideLo, sideLo + 1, sideLo + 2}, {sideHi, sideHi - 1, sideHi - 2}}) {
                for (int k = 0; k < 2; k++) {
                    int v = band[k];
                    set(level, ax ? u : v, y, ax ? v : u, th.pillar());
                }
                if (u > lo + 1 && u < hi - 1) {
                    set(level, ax ? u : band[2], y + 1, ax ? band[2] : u, rail);
                    set(level, ax ? u : band[2], y, ax ? band[2] : u, th.pillar());
                }
            }
        }
        // ladders up at the low end of each walkway, against the end wall
        for (int v : new int[]{sideLo + 1, sideHi - 1}) {
            net.minecraft.core.Direction face = ax ? net.minecraft.core.Direction.EAST : net.minecraft.core.Direction.SOUTH;
            for (int yy = room.floorY + 1; yy <= y + 1; yy++) {
                BlockPos p = ax ? new BlockPos(lo, yy, v) : new BlockPos(v, yy, lo);
                if (yy == y) {
                    set(level, p.getX(), yy, p.getZ(), Blocks.AIR.defaultBlockState());
                }
                set(level, p.getX(), yy, p.getZ(), Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, face));
            }
        }
        // cover: low walls on the floor to duck behind
        RandomSource r = RandomSource.create(room.minX * 31L + room.minZ);
        BlockPos c = room.centre();
        for (int k = 0; k < 6; k++) {
            int x = room.minX + 3 + r.nextInt(Math.max(1, room.maxX - room.minX - 5)), z = room.minZ + 4 + r.nextInt(Math.max(1, room.maxZ - room.minZ - 7));
            if (Math.abs(x - c.getX()) <= 1 && Math.abs(z - c.getZ()) <= 1 || nearDoor(room, new BlockPos(x, room.floorY + 1, z))) {
                continue;
            }
            for (int t = 0; t < 2; t++) {
                int xx = ax ? x : x + t, zz = ax ? z + t : z;
                set(level, xx, room.floorY + 1, zz, th.pillar());
                set(level, xx, room.floorY + 2, zz, th.wall()[0]);
            }
        }
    }

    /** Where archers stand on a balcony hall's walkways. */
    public static List<BlockPos> balconySpots(Dungeon.Room room) {
        List<BlockPos> out = new ArrayList<>();
        boolean ax = alongX(room);
        int y = room.floorY + 5;
        int lo = ax ? room.minX : room.minZ, hi = ax ? room.maxX : room.maxZ;
        int sideLo = ax ? room.minZ : room.minX, sideHi = ax ? room.maxZ : room.maxX;
        for (int u = lo + 3; u <= hi - 2; u += 3) {
            out.add(ax ? new BlockPos(u, y, sideLo) : new BlockPos(sideLo, y, u));
            out.add(ax ? new BlockPos(u, y, sideHi) : new BlockPos(sideHi, y, u));
        }
        return out;
    }

    /** The stone set into a rune hall's floor. */
    public static BlockState rune(GateTier t) {
        return switch (t) {
            case PALE -> Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
            case AMBER -> Blocks.CHISELED_SANDSTONE.defaultBlockState();
            case CRIMSON -> Blocks.CHISELED_NETHER_BRICKS.defaultBlockState();
            case VIOLET -> Blocks.PURPUR_PILLAR.defaultBlockState();
            case BLACK -> Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState();
        };
    }

    /** Where a gallery's stone knights stand: a row a step in from each long wall, three apart, clear of the doors. */
    public static List<BlockPos> plinths(Dungeon.Room room) {
        List<BlockPos> out = new ArrayList<>();
        boolean alongX = (room.maxX - room.minX) >= (room.maxZ - room.minZ);
        if (alongX) {
            for (int x = room.minX + 2; x <= room.maxX - 2; x += 3) {
                for (int z : new int[]{room.minZ + 1, room.maxZ - 1}) {
                    out.add(new BlockPos(x, room.floorY + 1, z));
                }
            }
        } else {
            for (int z = room.minZ + 2; z <= room.maxZ - 2; z += 3) {
                for (int x : new int[]{room.minX + 1, room.maxX - 1}) {
                    out.add(new BlockPos(x, room.floorY + 1, z));
                }
            }
        }
        out.removeIf(p -> nearDoor(room, p));
        return out;
    }

    /** A shrine: a black altar with a soul lantern on it, lit candles round it, on a dais of polished stone. */
    private static void shrine(ServerLevel level, Dungeon.Room room) {
        BlockPos c = room.centre();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                set(level, c.getX() + dx, room.floorY, c.getZ() + dz, Math.abs(dx) == 2 || Math.abs(dz) == 2
                        ? Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState() : Blocks.POLISHED_BLACKSTONE.defaultBlockState());
                for (int y = 1; y <= 2; y++) {
                    set(level, c.getX() + dx, room.floorY + y, c.getZ() + dz, Blocks.AIR.defaultBlockState());
                }
            }
        }
        set(level, c.getX(), c.getY(), c.getZ(), Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState());
        set(level, c.getX(), c.getY() + 1, c.getZ(), Blocks.SOUL_LANTERN.defaultBlockState());
        for (int[] o : new int[][]{{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) {
            set(level, c.getX() + o[0], c.getY(), c.getZ() + o[1], Blocks.CANDLE.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3).setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
        }
        room.altar = c;
    }

    /** Where the way-out gate stands in the first room: against the wall behind you as you arrive. */
    public static BlockPos exitSpot(Dungeon d) {
        Dungeon.Room s = d.rooms.get(0);
        BlockPos c = s.centre();
        int dx = Integer.signum(d.entry.getX() - c.getX()), dz = Integer.signum(d.entry.getZ() - c.getZ());
        return c.offset(-dx * 3, 0, -dz * 3);
    }

    /** A random walk over the grid with no cell visited twice, mostly heading one way. */
    private static List<int[]> path(int n, RandomSource r) {
        int[][] dirs = {{1, 0}, {0, 1}, {0, -1}, {-1, 0}};
        for (int attempt = 0; attempt < 60; attempt++) {
            List<int[]> out = new ArrayList<>();
            Set<Long> seen = new HashSet<>();
            int x = 0, z = 0;
            out.add(new int[]{0, 0});
            seen.add(0L);
            boolean ok = true;
            for (int i = 1; i < n && ok; i++) {
                List<int[]> opts = new ArrayList<>();
                for (int[] dd : dirs) {
                    int nx = x + dd[0], nz = z + dd[1];
                    if (!seen.contains(key(nx, nz))) {
                        int w = dd[0] == 1 ? 3 : dd[0] == -1 ? 1 : 2;
                        for (int k = 0; k < w; k++) {
                            opts.add(new int[]{nx, nz});
                        }
                    }
                }
                if (opts.isEmpty()) {
                    ok = false;
                    break;
                }
                int[] pick = opts.get(r.nextInt(opts.size()));
                x = pick[0];
                z = pick[1];
                seen.add(key(x, z));
                out.add(pick);
            }
            if (ok) {
                return out;
            }
        }
        List<int[]> line = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            line.add(new int[]{i, 0});
        }
        return line;
    }

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    private static void set(ServerLevel level, int x, int y, int z, BlockState st) {
        level.setBlock(new BlockPos(x, y, z), st, 2 | 16);
    }

    private static BlockState pick(BlockState[] a, RandomSource r) {
        return a[r.nextInt(a.length)];
    }

    /** Floor, walls, ceiling and the air inside; pillars in the bigger rooms; lights in the ceiling. */
    private static void carve(ServerLevel level, Dungeon.Room rm, Theme th, RandomSource r) {
        int y0 = rm.floorY, y1 = y0 + rm.height + 1;
        for (int x = rm.minX - 1; x <= rm.maxX + 1; x++) {
            for (int z = rm.minZ - 1; z <= rm.maxZ + 1; z++) {
                boolean wall = x < rm.minX || x > rm.maxX || z < rm.minZ || z > rm.maxZ || !inRound(rm, x, z);
                set(level, x, y0, z, pick(th.floor(), r));
                set(level, x, y1, z, pick(th.wall(), r));
                for (int y = y0 + 1; y < y1; y++) {
                    set(level, x, y, z, wall ? pick(th.wall(), r) : Blocks.AIR.defaultBlockState());
                }
            }
        }
        int hx = (rm.maxX - rm.minX) / 2, hz = (rm.maxZ - rm.minZ) / 2;
        if (hx >= 6 && hz >= 6 && !rm.master) {
            for (int sx = -1; sx <= 1; sx += 2) {
                for (int sz = -1; sz <= 1; sz += 2) {
                    int px = (rm.minX + rm.maxX) / 2 + sx * (hx - 2), pz = (rm.minZ + rm.maxZ) / 2 + sz * (hz - 2);
                    for (int y = y0 + 1; y < y1; y++) {
                        set(level, px, y, pz, th.pillar());
                    }
                }
            }
        }
        // lights: hung from the ceiling (lanterns) or set into it, on a loose grid
        boolean hanging = th.light().hasProperty(LanternBlock.HANGING);
        for (int x = rm.minX + 2; x <= rm.maxX - 2; x += 4) {
            for (int z = rm.minZ + 2; z <= rm.maxZ - 2; z += 4) {
                if (!inRound(rm, x, z)) {
                    continue;
                }
                if (hanging) {
                    set(level, x, y1 - 1, z, th.light());
                } else {
                    set(level, x, y1, z, th.light());
                }
            }
        }
        if (rm.start) {
            // a ring of the gate's light in the floor where you arrive
            int cx = (rm.minX + rm.maxX) / 2, cz = (rm.minZ + rm.maxZ) / 2;
            for (int[] p : new int[][]{{-2, 0}, {2, 0}, {0, -2}, {0, 2}}) {
                set(level, cx + p[0], y0, cz + p[1], th.floorLight());
            }
        }
        if (rm.master) {
            int cx = (rm.minX + rm.maxX) / 2, cz = (rm.minZ + rm.maxZ) / 2;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    set(level, cx + dx, y0, cz + dz, th.floorLight());
                }
            }
        }
    }

    /** The master's hall is round: inside the circle that fits its box. Every other hall is its whole box. */
    private static boolean inRound(Dungeon.Room rm, int x, int z) {
        if (!rm.master) {
            return true;
        }
        double cx = (rm.minX + rm.maxX) / 2.0D, cz = (rm.minZ + rm.maxZ) / 2.0D, rad = (rm.maxX - rm.minX) / 2.0D + 0.5D;
        double dx = x - cx, dz = z - cz;
        return dx * dx + dz * dz <= rad * rad;
    }

    /**
     * The master's arena: a ring of eight pillars, braziers by the wall, a ring of the gate's light round the middle, a
     * path of dressed stone from the door to a throne on a dais across the hall, and something of the gate's own.
     */
    private static void arena(ServerLevel level, Dungeon.Room rm, Theme th, GateTier tier, RandomSource r, int dirX, int dirZ) {
        int cx = (rm.minX + rm.maxX) / 2, cz = (rm.minZ + rm.maxZ) / 2, y0 = rm.floorY, top = y0 + rm.height;
        int rad = (rm.maxX - rm.minX) / 2;
        boolean dark = tier == GateTier.VIOLET || tier == GateTier.BLACK;
        // the ring of pillars, off the door lines, each topped with a light
        for (int k = 0; k < 8; k++) {
            double ang = Math.PI / 8.0D + k * Math.PI / 4.0D;
            int px = cx + (int) Math.round(Math.cos(ang) * 7.0D), pz = cz + (int) Math.round(Math.sin(ang) * 7.0D);
            for (int y = y0 + 1; y <= top; y++) {
                set(level, px, y, pz, th.pillar());
            }
            set(level, px, top - 1, pz, th.floorLight());
            switch (tier) {
                case PALE -> set(level, px, y0 + 1, pz + 1, Blocks.BONE_BLOCK.defaultBlockState());
                case VIOLET -> set(level, px, y0 + 1, pz - 1, Blocks.AMETHYST_CLUSTER.defaultBlockState());
                case BLACK -> {
                    for (int y = top - 3; y < top; y++) {
                        set(level, px + 1, y, pz, Blocks.CHAIN.defaultBlockState());
                    }
                }
                default -> {
                }
            }
        }
        // the ring of light round the middle, dotted
        for (int k = 0; k < 16; k += 2) {
            double ang = k * Math.PI / 8.0D;
            set(level, cx + (int) Math.round(Math.cos(ang) * 4.0D), y0, cz + (int) Math.round(Math.sin(ang) * 4.0D), th.floorLight());
        }
        // braziers on the diagonals, close to the wall
        BlockState brazier = (dark ? Blocks.SOUL_CAMPFIRE : Blocks.CAMPFIRE).defaultBlockState();
        for (int k = 0; k < 4; k++) {
            double ang = Math.PI / 4.0D + k * Math.PI / 2.0D;
            int bx = cx + (int) Math.round(Math.cos(ang) * (rad - 2)), bz = cz + (int) Math.round(Math.sin(ang) * (rad - 2));
            set(level, bx, y0 + 1, bz, th.pillar());
            set(level, bx, y0 + 2, bz, brazier);
        }
        // a path from the door to the throne, and the throne on its dais across the hall
        BlockState path = th.wall()[th.wall().length - 1];
        for (int t = -rad; t <= rad - 3; t++) {
            for (int w = -1; w <= 1; w++) {
                int x = cx + dirX * t + (dirX == 0 ? w : 0), z = cz + dirZ * t + (dirZ == 0 ? w : 0);
                if (Math.abs(t) > 2) {
                    set(level, x, y0, z, w == 0 ? path : th.pillar());
                }
            }
        }
        int tx = cx + dirX * (rad - 2), tz = cz + dirZ * (rad - 2);
        for (int a = -2; a <= 2; a++) {
            for (int b = 0; b <= 1; b++) {
                int x = tx + (dirX == 0 ? a : dirX * b), z = tz + (dirZ == 0 ? a : dirZ * b);
                set(level, x, y0 + 1, z, th.pillar());
            }
        }
        net.minecraft.core.Direction facing = net.minecraft.core.Direction.fromDelta(-dirX, 0, -dirZ);
        if (facing == null) {
            facing = net.minecraft.core.Direction.NORTH;
        }
        BlockState seat = (dark ? Blocks.POLISHED_BLACKSTONE_STAIRS : Blocks.STONE_BRICK_STAIRS).defaultBlockState()
                .setValue(net.minecraft.world.level.block.StairBlock.FACING, facing.getOpposite());
        set(level, tx, y0 + 2, tz, seat);
        for (int y = y0 + 2; y <= y0 + 5; y++) {
            set(level, tx + dirX, y, tz + dirZ, th.pillar());
        }
        set(level, tx + dirX, y0 + 6, tz + dirZ, th.floorLight());
        for (int a = -1; a <= 1; a += 2) {
            int x = tx + (dirX == 0 ? a * 2 : 0), z = tz + (dirZ == 0 ? a * 2 : 0);
            set(level, x, y0 + 2, z, brazier);
        }
        // the gate's own touch
        for (int i = 0; i < 6; i++) {
            double ang = r.nextDouble() * Math.PI * 2.0D, d = 3.0D + r.nextDouble() * (rad - 5);
            int x = cx + (int) Math.round(Math.cos(ang) * d), z = cz + (int) Math.round(Math.sin(ang) * d);
            switch (tier) {
                case AMBER -> set(level, x, y0, z, Blocks.SMOOTH_RED_SANDSTONE.defaultBlockState());
                case CRIMSON -> {
                    set(level, x, y0, z, Blocks.NETHER_WART_BLOCK.defaultBlockState());
                    set(level, x, top, z, Blocks.NETHER_WART_BLOCK.defaultBlockState());
                    for (int y = top - 1; y > top - 4; y--) {
                        set(level, x, y, z, y == top - 3 ? Blocks.WEEPING_VINES.defaultBlockState() : Blocks.WEEPING_VINES_PLANT.defaultBlockState());
                    }
                }
                case VIOLET -> set(level, x, top - 1, z, Blocks.END_ROD.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.EndRodBlock.FACING, net.minecraft.core.Direction.DOWN));
                case BLACK -> set(level, x, y0, z, Blocks.CRYING_OBSIDIAN.defaultBlockState());
                case PALE -> set(level, x, top, z, Blocks.COBWEB.defaultBlockState());
            }
        }
    }

    /**
     * Every fight hall gets pilasters down its walls, beams across its ceiling and a border to its floor, and one thing
     * of its own: a grid of pillars, heaps of fallen stone, or a pair of braziers down the middle.
     */
    private static void dress(ServerLevel level, Dungeon.Room rm, Theme th, RandomSource r) {
        int y0 = rm.floorY, y1 = y0 + rm.height + 1;
        for (int x = rm.minX; x <= rm.maxX; x++) {
            for (int z = rm.minZ; z <= rm.maxZ; z++) {
                boolean border = x == rm.minX || x == rm.maxX || z == rm.minZ || z == rm.maxZ;
                if (border && !nearDoor(rm, new BlockPos(x, y0 + 1, z))) {
                    set(level, x, y0, z, th.wall()[0]);
                }
            }
        }
        for (int x = rm.minX + 1; x < rm.maxX; x += 4) {
            for (int z : new int[]{rm.minZ - 1, rm.maxZ + 1}) {
                if (!nearDoor(rm, new BlockPos(x, y0 + 1, z))) {
                    for (int y = y0 + 1; y < y1; y++) {
                        set(level, x, y, z, th.pillar());
                    }
                }
            }
            if (rm.height >= 6) {
                for (int z = rm.minZ; z <= rm.maxZ; z++) {
                    set(level, x, y1 - 1, z, th.pillar());
                }
            }
        }
        for (int z = rm.minZ + 1; z < rm.maxZ; z += 4) {
            for (int x : new int[]{rm.minX - 1, rm.maxX + 1}) {
                if (!nearDoor(rm, new BlockPos(x, y0 + 1, z))) {
                    for (int y = y0 + 1; y < y1; y++) {
                        set(level, x, y, z, th.pillar());
                    }
                }
            }
        }
        int cx = (rm.minX + rm.maxX) / 2, cz = (rm.minZ + rm.maxZ) / 2;
        switch (r.nextInt(3)) {
            case 0 -> {
                for (int x = rm.minX + 3; x <= rm.maxX - 3; x += 4) {
                    for (int z = rm.minZ + 3; z <= rm.maxZ - 3; z += 4) {
                        if ((Math.abs(x - cx) > 1 || Math.abs(z - cz) > 1) && !nearDoor(rm, new BlockPos(x, y0 + 1, z))) {
                            for (int y = y0 + 1; y < y1; y++) {
                                set(level, x, y, z, th.pillar());
                            }
                        }
                    }
                }
            }
            case 1 -> {
                for (int i = 0; i < 4; i++) {
                    int x = rm.minX + 1 + r.nextInt(Math.max(1, rm.maxX - rm.minX - 1)), z = rm.minZ + 1 + r.nextInt(Math.max(1, rm.maxZ - rm.minZ - 1));
                    if (nearDoor(rm, new BlockPos(x, y0 + 1, z)) || (Math.abs(x - cx) <= 1 && Math.abs(z - cz) <= 1)) {
                        continue;
                    }
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            if (r.nextInt(3) > 0) {
                                set(level, x + dx, y0 + 1, z + dz, pick(th.wall(), r));
                            }
                        }
                    }
                    set(level, x, y0 + 2, z, pick(th.wall(), r));
                }
            }
            default -> {
                BlockState fire = Blocks.CAMPFIRE.defaultBlockState();
                for (int a = -1; a <= 1; a += 2) {
                    int x = (rm.maxX - rm.minX) >= (rm.maxZ - rm.minZ) ? cx + a * 3 : cx, z = (rm.maxX - rm.minX) >= (rm.maxZ - rm.minZ) ? cz : cz + a * 3;
                    set(level, x, y0 + 1, z, th.pillar());
                    set(level, x, y0 + 2, z, fire);
                }
            }
        }
    }

    /** A corridor three wide and three high from one room's wall to the next, its two doorways opened. */
    private static void corridor(ServerLevel level, Dungeon.Room a, Dungeon.Room b, int[] ca, int[] cb, Theme th, GateTier tier) {
        RandomSource r = RandomSource.create(((long) a.minX << 20) ^ b.minZ);
        int y0 = a.floorY;
        int dx = cb[0] - ca[0], dz = cb[1] - ca[1];
        if (dx != 0) {
            int z = (a.minZ + a.maxZ) / 2;
            int xa = dx > 0 ? a.maxX + 1 : a.minX - 1;
            int xb = dx > 0 ? b.minX - 1 : b.maxX + 1;
            int from = Math.min(xa, xb), to = Math.max(xa, xb);
            for (int x = from; x <= to; x++) {
                for (int w = -2; w <= 2; w++) {
                    for (int y = y0; y <= y0 + 4; y++) {
                        boolean edge = Math.abs(w) == 2 || y == y0 || y == y0 + 4;
                        if (x == xa || x == xb) {
                            if (!edge) {
                                set(level, x, y, z + w, Blocks.AIR.defaultBlockState());
                                (x == xa ? a : b).seals.add(new BlockPos(x, y, z + w));
                            }
                            continue;
                        }
                        set(level, x, y, z + w, !edge ? Blocks.AIR.defaultBlockState() : y == y0 ? pick(th.floor(), r) : pick(th.wall(), r));
                    }
                }
                if ((x - from) % 5 == 2 && x != xa && x != xb) {
                    set(level, x, y0, z, th.floorLight());
                }
            }
            // now and then a cache in a niche of the wall
            if (to - from >= 5 && r.nextFloat() < 0.4F) {
                cache(level, (from + to) / 2, y0 + 1, z + (r.nextBoolean() ? 2 : -2), tier, 0);
            }
        } else {
            int x = (a.minX + a.maxX) / 2;
            int za = dz > 0 ? a.maxZ + 1 : a.minZ - 1;
            int zb = dz > 0 ? b.minZ - 1 : b.maxZ + 1;
            int from = Math.min(za, zb), to = Math.max(za, zb);
            for (int z = from; z <= to; z++) {
                for (int w = -2; w <= 2; w++) {
                    for (int y = y0; y <= y0 + 4; y++) {
                        boolean edge = Math.abs(w) == 2 || y == y0 || y == y0 + 4;
                        if (z == za || z == zb) {
                            if (!edge) {
                                set(level, x + w, y, z, Blocks.AIR.defaultBlockState());
                                (z == za ? a : b).seals.add(new BlockPos(x + w, y, z));
                            }
                            continue;
                        }
                        set(level, x + w, y, z, !edge ? Blocks.AIR.defaultBlockState() : y == y0 ? pick(th.floor(), r) : pick(th.wall(), r));
                    }
                }
                if ((z - from) % 5 == 2 && z != za && z != zb) {
                    set(level, x, y0, z, th.floorLight());
                }
            }
            if (to - from >= 5 && r.nextFloat() < 0.4F) {
                cache(level, x + (r.nextBoolean() ? 2 : -2), y0 + 1, (from + to) / 2, tier, 0);
            }
        }
    }

    /** A little ruin: rubble and bones by the walls, webs in the corners (kept clear of the doorways). */
    private static void decorate(ServerLevel level, Dungeon.Room rm, Theme th, RandomSource r) {
        if (rm.start) {
            return;
        }
        if (!rm.master) {
            dress(level, rm, th, r);
        }
        int n = 4 + r.nextInt(5);
        for (int i = 0; i < n; i++) {
            int side = r.nextInt(4);
            int x = side < 2 ? (side == 0 ? rm.minX : rm.maxX) : rm.minX + r.nextInt(rm.maxX - rm.minX + 1);
            int z = side >= 2 ? (side == 2 ? rm.minZ : rm.maxZ) : rm.minZ + r.nextInt(rm.maxZ - rm.minZ + 1);
            BlockPos p = new BlockPos(x, rm.floorY + 1, z);
            if (nearDoor(rm, p)) {
                continue;
            }
            BlockState st = pick(th.deco(), r);
            if (st.is(Blocks.CHAIN)) {
                set(level, x, rm.floorY + rm.height, z, st);
            } else {
                set(level, x, rm.floorY + 1, z, st);
            }
        }
        if (th.webs()) {
            for (int[] c : new int[][]{{rm.minX, rm.minZ}, {rm.maxX, rm.minZ}, {rm.minX, rm.maxZ}, {rm.maxX, rm.maxZ}}) {
                if (r.nextInt(3) > 0) {
                    set(level, c[0], rm.floorY + rm.height, c[1], Blocks.COBWEB.defaultBlockState());
                }
            }
        }
    }

    /** A hall back to a plain floor and open air (its gate's shape, knolls, pools and pits undone). */
    private static void flatten(ServerLevel level, Dungeon d, Dungeon.Room rm) {
        Theme th = theme(d);
        RandomSource r = RandomSource.create(d.seed ^ rm.minX);
        int y0 = rm.floorY, y1 = y0 + rm.height + 1;
        for (int x = rm.minX; x <= rm.maxX; x++) {
            for (int z = rm.minZ; z <= rm.maxZ; z++) {
                set(level, x, y0 - 1, z, pick(th.wall(), r));
                set(level, x, y0, z, pick(th.floor(), r));
                for (int y = y0 + 1; y < y1 - 1; y++) {
                    set(level, x, y, z, Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    /** A hall where it is only a fight (its shape and footing can be the gate's own without spoiling a trial's set piece). */
    private static boolean plainFight(Dungeon.Room rm) {
        return !rm.start && !rm.master && !rm.side
                && (rm.kind == Dungeon.Room.NORMAL || rm.kind == Dungeon.Room.LIEUTENANT || rm.kind == Dungeon.Room.VAULT);
    }

    private static boolean nearDoor(Dungeon.Room rm, int x, int z, int r) {
        for (BlockPos s : rm.seals) {
            if (Math.abs(s.getX() - x) <= r && Math.abs(s.getZ() - z) <= r) {
                return true;
            }
        }
        return false;
    }

    /** Smooth noise in [0, 1) over the floor plan (value noise on a grid of {@code cell}). */
    private static double noise(long seed, int x, int z, int cell) {
        int gx = Math.floorDiv(x, cell), gz = Math.floorDiv(z, cell);
        double fx = (x - gx * cell) / (double) cell, fz = (z - gz * cell) / (double) cell;
        double a = hash(seed, gx, gz), b = hash(seed, gx + 1, gz), c = hash(seed, gx, gz + 1), e = hash(seed, gx + 1, gz + 1);
        double sx = fx * fx * (3 - 2 * fx), sz = fz * fz * (3 - 2 * fz);
        return (a + (b - a) * sx) * (1 - sz) + (c + (e - c) * sx) * sz;
    }

    private static double hash(long seed, int x, int z) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }

    /** How far a floor cell is from the nearest wall of the room's box. */
    private static int edge(Dungeon.Room rm, int x, int z) {
        return Math.min(Math.min(x - rm.minX, rm.maxX - x), Math.min(z - rm.minZ, rm.maxZ - z));
    }

    private static void layout(ServerLevel level, Dungeon d, Dungeon.Room rm, Theme th, RandomSource r) {
        switch (d.type.layout) {
            case HALLS -> plan(level, rm, th, r);
            case CAVERNS -> cavern(level, d, rm, th, r);
            case ISLANDS -> islands(level, d, rm, th, r);
            case FLOODED -> flood(level, d, rm, th, r);
        }
    }

    /**
     * A hall's plan: a cross, an octagon, an oval, a nave between two rows of columns, a raised dais in the middle, or the
     * plain box. The way through each doorway is always kept.
     */
    private static void plan(ServerLevel level, Dungeon.Room rm, Theme th, RandomSource r) {
        int y0 = rm.floorY, y1 = y0 + rm.height + 1;
        int cx = (rm.minX + rm.maxX) / 2, cz = (rm.minZ + rm.maxZ) / 2, hx = (rm.maxX - rm.minX) / 2, hz = (rm.maxZ - rm.minZ) / 2;
        int shape = r.nextInt(6);
        for (int x = rm.minX; x <= rm.maxX; x++) {
            for (int z = rm.minZ; z <= rm.maxZ; z++) {
                int dx = Math.abs(x - cx), dz = Math.abs(z - cz);
                boolean wall = switch (shape) {
                    case 1 -> dx > 2 && dz > 2 && dx + dz > Math.min(hx, hz) + 1; // a cross: the corners filled
                    case 2 -> dx + dz > hx + hz - 3; // an octagon: the corners cut off
                    case 3 -> (dx / (hx + 0.6D)) * (dx / (hx + 0.6D)) + (dz / (hz + 0.6D)) * (dz / (hz + 0.6D)) > 1.0D; // an oval
                    default -> false;
                };
                if (wall && !nearDoor(rm, x, z, 2)) {
                    for (int y = y0 + 1; y < y1; y++) {
                        set(level, x, y, z, pick(th.wall(), r));
                    }
                }
            }
        }
        if (shape == 4) {
            // a nave: two rows of columns down the long way, lights between them
            boolean ax = alongX(rm);
            for (int u = (ax ? rm.minX : rm.minZ) + 2; u <= (ax ? rm.maxX : rm.maxZ) - 2; u += 3) {
                for (int side = -1; side <= 1; side += 2) {
                    int x = ax ? u : cx + side * Math.max(2, hx - 2), z = ax ? cz + side * Math.max(2, hz - 2) : u;
                    if (nearDoor(rm, x, z, 2)) {
                        continue;
                    }
                    for (int y = y0 + 1; y < y1; y++) {
                        set(level, x, y, z, th.pillar());
                    }
                }
            }
        } else if (shape == 5) {
            // a raised dais in the middle, one step up, a light at each corner
            int ax = Math.max(1, hx - 3), az = Math.max(1, hz - 3);
            for (int x = cx - ax; x <= cx + ax; x++) {
                for (int z = cz - az; z <= cz + az; z++) {
                    set(level, x, y0 + 1, z, pick(th.floor(), r));
                }
            }
            for (int[] c : new int[][]{{-ax, -az}, {ax, -az}, {-ax, az}, {ax, az}}) {
                set(level, cx + c[0], y0 + 1, cz + c[1], th.floorLight());
            }
        }
    }

    /**
     * A cavern: its walls bulge in, its floor rises in knolls, rock hangs from the roof and stands up from the floor in
     * columns to take cover behind; the doorways and the middle are kept clear.
     */
    private static void cavern(ServerLevel level, Dungeon d, Dungeon.Room rm, Theme th, RandomSource r) {
        int y0 = rm.floorY, y1 = y0 + rm.height + 1;
        int cx = (rm.minX + rm.maxX) / 2, cz = (rm.minZ + rm.maxZ) / 2;
        long seed = d.seed ^ rm.minX * 341873128712L ^ rm.minZ * 132897987541L;
        for (int x = rm.minX; x <= rm.maxX; x++) {
            for (int z = rm.minZ; z <= rm.maxZ; z++) {
                int e = edge(rm, x, z);
                boolean door = nearDoor(rm, x, z, 3), middle = Math.abs(x - cx) <= 2 && Math.abs(z - cz) <= 2;
                double n = noise(seed, x, z, 3);
                if (!door && !middle && ((e == 0 && n > 0.3D) || (e == 1 && n > 0.5D) || (e == 2 && n > 0.78D))) {
                    for (int y = y0 + 1; y < y1; y++) {
                        set(level, x, y, z, pick(th.wall(), r));
                    }
                    continue;
                }
                double k = noise(seed + 77L, x, z, 4);
                if (!door && !middle && e >= 2 && k > 0.66D) {
                    set(level, x, y0 + 1, z, pick(th.floor(), r)); // a knoll
                }
                double c = noise(seed + 151L, x, z, 2);
                if (c > 0.55D) {
                    set(level, x, y1 - 1, z, pick(th.wall(), r));
                    if (c > 0.8D) {
                        set(level, x, y1 - 2, z, pick(th.wall(), r));
                    }
                }
            }
        }
        // columns of rock to fight round
        int n = 3 + r.nextInt(4);
        for (int i = 0; i < n; i++) {
            int x = rm.minX + 3 + r.nextInt(Math.max(1, rm.maxX - rm.minX - 5)), z = rm.minZ + 3 + r.nextInt(Math.max(1, rm.maxZ - rm.minZ - 5));
            if (nearDoor(rm, x, z, 3) || (Math.abs(x - cx) <= 2 && Math.abs(z - cz) <= 2)) {
                continue;
            }
            int h = r.nextInt(3) == 0 ? rm.height : 2 + r.nextInt(2);
            for (int y = y0 + 1; y <= y0 + h; y++) {
                set(level, x, y, z, pick(th.wall(), r));
                if (h > 3 && r.nextBoolean()) {
                    set(level, x + (r.nextBoolean() ? 1 : -1), y, z, pick(th.wall(), r));
                }
            }
        }
    }

    /**
     * Islands: the floor falls away (to lava, water or nothing) but for an island in the middle, a few more about it,
     * and bridges from every doorway and between the islands. Being knocked off is the danger.
     */
    private static void islands(ServerLevel level, Dungeon d, Dungeon.Room rm, Theme th, RandomSource r) {
        int y0 = rm.floorY;
        int cx = (rm.minX + rm.maxX) / 2, cz = (rm.minZ + rm.maxZ) / 2;
        int w = rm.maxX - rm.minX + 1, h = rm.maxZ - rm.minZ + 1;
        boolean[][] solid = new boolean[w][h];
        java.util.function.BiConsumer<Integer, Integer> keep = (x, z) -> {
            if (x >= rm.minX && x <= rm.maxX && z >= rm.minZ && z <= rm.maxZ) {
                solid[x - rm.minX][z - rm.minZ] = true;
            }
        };
        // the middle island
        int rad = 3 + r.nextInt(2);
        disc(keep, cx, cz, rad);
        // more about it, each joined to the middle
        List<int[]> isles = new ArrayList<>();
        int extra = 2 + r.nextInt(3);
        for (int i = 0; i < extra * 3 && isles.size() < extra; i++) {
            int ix = rm.minX + 2 + r.nextInt(Math.max(1, w - 4)), iz = rm.minZ + 2 + r.nextInt(Math.max(1, h - 4));
            if (Math.abs(ix - cx) + Math.abs(iz - cz) < rad + 3) {
                continue;
            }
            isles.add(new int[]{ix, iz});
            disc(keep, ix, iz, 1 + r.nextInt(2));
            bridge(keep, ix, iz, cx, cz, 1);
        }
        // a bridge from each doorway straight to the middle, as wide as the doorway
        for (BlockPos sp : rm.seals) {
            if (sp.getY() != y0 + 1) {
                continue;
            }
            int sx = Mth.clamp(sp.getX(), rm.minX, rm.maxX), sz = Mth.clamp(sp.getZ(), rm.minZ, rm.maxZ);
            bridge(keep, sx, sz, sx == rm.minX || sx == rm.maxX ? cx : sx, sz == rm.minZ || sz == rm.maxZ ? cz : sz, 0);
        }
        BlockState liquid = th.liquid();
        boolean drop = liquid.isAir();
        int depth = drop ? 7 : 1;
        for (int x = rm.minX - 1; x <= rm.maxX + 1; x++) {
            for (int z = rm.minZ - 1; z <= rm.maxZ + 1; z++) {
                boolean in = x >= rm.minX && x <= rm.maxX && z >= rm.minZ && z <= rm.maxZ;
                boolean pit = in && !solid[x - rm.minX][z - rm.minZ];
                for (int y = y0 - depth; y < y0; y++) {
                    // under the pits the drop (or a bed for the liquid); round them, solid rock
                    set(level, x, y, z, pit && drop && y > y0 - depth ? Blocks.AIR.defaultBlockState() : pick(th.wall(), r));
                }
                if (pit) {
                    set(level, x, y0, z, drop ? Blocks.AIR.defaultBlockState() : liquid);
                    set(level, x, y0 + 1, z, Blocks.AIR.defaultBlockState());
                    set(level, x, y0 + 2, z, Blocks.AIR.defaultBlockState());
                } else if (in && edgeOfIsland(solid, x - rm.minX, z - rm.minZ)) {
                    set(level, x, y0, z, th.pillar()); // a rim of dressed stone round each island
                }
            }
        }
        if (drop) {
            // a faint light far down, so the drop reads as a drop
            for (int i = 0; i < 4; i++) {
                int x = rm.minX + r.nextInt(w), z = rm.minZ + r.nextInt(h);
                if (!solid[x - rm.minX][z - rm.minZ]) {
                    set(level, x, y0 - depth, z, th.floorLight());
                }
            }
        }
    }

    private static boolean edgeOfIsland(boolean[][] solid, int x, int z) {
        for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            int a = x + o[0], b = z + o[1];
            if (a >= 0 && b >= 0 && a < solid.length && b < solid[0].length && !solid[a][b]) {
                return true;
            }
        }
        return false;
    }

    private static void disc(java.util.function.BiConsumer<Integer, Integer> keep, int cx, int cz, int rad) {
        for (int x = cx - rad; x <= cx + rad; x++) {
            for (int z = cz - rad; z <= cz + rad; z++) {
                if ((x - cx) * (x - cx) + (z - cz) * (z - cz) <= rad * rad + rad) {
                    keep.accept(x, z);
                }
            }
        }
    }

    /** A walkway from one point to another (first along x, then along z), {@code half} cells to each side. */
    private static void bridge(java.util.function.BiConsumer<Integer, Integer> keep, int ax, int az, int bx, int bz, int half) {
        int x = ax, z = az;
        while (x != bx) {
            for (int o = -half; o <= half; o++) {
                keep.accept(x, z + o);
            }
            x += Integer.signum(bx - x);
        }
        while (z != bz) {
            for (int o = -half; o <= half; o++) {
                keep.accept(x + o, z);
            }
            z += Integer.signum(bz - z);
        }
        keep.accept(bx, bz);
    }

    /** A flooded hall: pools of standing water over much of the floor (slow going, and the drowned at home in it). */
    private static void flood(ServerLevel level, Dungeon d, Dungeon.Room rm, Theme th, RandomSource r) {
        int y0 = rm.floorY;
        int cx = (rm.minX + rm.maxX) / 2, cz = (rm.minZ + rm.maxZ) / 2;
        long seed = d.seed ^ rm.minZ * 9871L ^ rm.minX * 7919L;
        for (int x = rm.minX - 1; x <= rm.maxX + 1; x++) {
            for (int z = rm.minZ - 1; z <= rm.maxZ + 1; z++) {
                set(level, x, y0 - 1, z, pick(th.wall(), r));
            }
        }
        for (int x = rm.minX; x <= rm.maxX; x++) {
            for (int z = rm.minZ; z <= rm.maxZ; z++) {
                boolean clear = nearDoor(rm, x, z, 2) || (Math.abs(x - cx) <= 1 && Math.abs(z - cz) <= 1);
                if (!clear && noise(seed, x, z, 3) > 0.42D && level.getBlockState(new BlockPos(x, y0 + 1, z)).isAir()) {
                    set(level, x, y0, z, Blocks.WATER.defaultBlockState());
                    if (r.nextInt(12) == 0) {
                        set(level, x, y0 + 1, z, Blocks.LILY_PAD.defaultBlockState());
                    }
                }
            }
        }
    }

    /**
     * Every room but the first gets its gate's own clutter: what lies on its floor (moss, snow, carpet), the odd thing of
     * the place by the walls; a frost gate's halls get braziers to stand by, a dark gate's lose half their lights.
     */
    private static void dressKind(ServerLevel level, Dungeon d, Dungeon.Room rm, Theme th, RandomSource r) {
        int y0 = rm.floorY, y1 = y0 + rm.height + 1;
        int cx = (rm.minX + rm.maxX) / 2, cz = (rm.minZ + rm.maxZ) / 2;
        boolean fight = !rm.side || rm.kind == Dungeon.Room.TREASURE;
        if (!th.cover().isAir()) {
            for (int x = rm.minX; x <= rm.maxX; x++) {
                for (int z = rm.minZ; z <= rm.maxZ; z++) {
                    BlockPos p = new BlockPos(x, y0 + 1, z);
                    if (r.nextInt(4) == 0 && level.getBlockState(p).isAir() && !level.getBlockState(p.below()).isAir()
                            && level.getFluidState(p.below()).isEmpty() && !nearDoor(rm, x, z, 1)) {
                        set(level, x, y0 + 1, z, th.cover());
                    }
                }
            }
        }
        if (th.accent().length > 0 && !rm.master) {
            int n = 3 + r.nextInt(4);
            for (int i = 0; i < n; i++) {
                int side = r.nextInt(4);
                int x = side < 2 ? (side == 0 ? rm.minX : rm.maxX) : rm.minX + r.nextInt(rm.maxX - rm.minX + 1);
                int z = side >= 2 ? (side == 2 ? rm.minZ : rm.maxZ) : rm.minZ + r.nextInt(rm.maxZ - rm.minZ + 1);
                BlockPos p = new BlockPos(x, y0 + 1, z);
                if (nearDoor(rm, x, z, 2) || !level.getBlockState(p).canBeReplaced() || level.getBlockState(p.below()).isAir()
                        || !level.getFluidState(p.below()).isEmpty()) {
                    continue;
                }
                BlockState st = pick(th.accent(), r);
                // (a candle and a campfire share the "lit" property: tell them apart by block, not by property)
                if (st.getBlock() instanceof net.minecraft.world.level.block.CandleBlock) {
                    st = st.setValue(net.minecraft.world.level.block.CandleBlock.LIT, true)
                            .setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 1 + r.nextInt(4));
                } else if (st.getBlock() instanceof net.minecraft.world.level.block.CampfireBlock) {
                    st = st.setValue(net.minecraft.world.level.block.CampfireBlock.LIT, true);
                }
                set(level, x, y0 + 1, z, st);
            }
        }
        crystals(level, d, rm, r);
        if (fight && d.type.hazard == GateType.Hazard.FROST && !rm.start) {
            // fires to stand by: the cold does not reach within four blocks of one
            int[][] at = {{cx - 3, cz - 3}, {cx + 3, cz + 3}, {cx + 3, cz - 3}, {cx - 3, cz + 3}};
            for (int i = 0; i < (rm.master ? 4 : 2 + r.nextInt(2)); i++) {
                int x = at[i][0], z = at[i][1];
                if (nearDoor(rm, x, z, 2) || !GateHazards.standable(level, new BlockPos(x, y0 + 1, z))) {
                    continue;
                }
                set(level, x, y0 + 1, z, Blocks.CAMPFIRE.defaultBlockState());
            }
        }
        if (d.type.hazard == GateType.Hazard.DARKNESS && !rm.master) {
            // a dark gate keeps fewer lights
            for (int x = rm.minX + 2; x <= rm.maxX - 2; x += 4) {
                for (int z = rm.minZ + 2; z <= rm.maxZ - 2; z += 4) {
                    if ((x + z) % 8 == 0) {
                        if (level.getBlockState(new BlockPos(x, y1 - 1, z)).is(th.light().getBlock())) {
                            set(level, x, y1 - 1, z, Blocks.AIR.defaultBlockState());
                        }
                        if (level.getBlockState(new BlockPos(x, y1, z)).is(th.light().getBlock())) {
                            set(level, x, y1, z, pick(th.wall(), r));
                        }
                    }
                }
            }
        }
    }

    /**
     * Mana crystals grow out of a room's walls, floor and roof: a few in a Pale gate, many in a Black one, more in its
     * master's hall. They are the one thing in a dungeon a pickaxe can take.
     */
    private static void crystals(ServerLevel level, Dungeon d, Dungeon.Room rm, RandomSource r) {
        if (rm.kind == Dungeon.Room.LIGHTLESS) {
            return; // they glow: the lightless hall stays dark
        }
        // the trial halls keep their floors clear (seals and runes to step on, the gauntlet's lanes, walkways, the pyre)
        boolean floor = rm.kind != Dungeon.Room.SEALS && rm.kind != Dungeon.Room.RUNES && rm.kind != Dungeon.Room.GAUNTLET
                && rm.kind != Dungeon.Room.BALCONY && rm.kind != Dungeon.Room.PYRE && rm.kind != Dungeon.Room.MIRROR
                && rm.kind != Dungeon.Room.HOLD && rm.kind != Dungeon.Room.WATCHERS;
        int tier = d.tier.ordinal();
        int y0 = rm.floorY, y1 = y0 + rm.height + 1;
        int want = (rm.side ? 1 : 2) + tier + r.nextInt(2 + tier) + (rm.master ? 3 : 0);
        int cx = (rm.minX + rm.maxX) / 2, cz = (rm.minZ + rm.maxZ) / 2;
        BlockState cluster = com.dusklegion.registry.DLBlocks.MANA_CRYSTAL_CLUSTER.get().defaultBlockState();
        for (int placed = 0, tries = 0; placed < want && tries < want * 14; tries++) {
            int side = r.nextInt(7);
            int x, y, z;
            net.minecraft.core.Direction face;
            if (side < 4) {
                y = y0 + 1 + r.nextInt(Math.max(1, Math.min(4, rm.height - 1)));
                x = side == 0 ? rm.minX : side == 1 ? rm.maxX : rm.minX + r.nextInt(rm.maxX - rm.minX + 1);
                z = side == 2 ? rm.minZ : side == 3 ? rm.maxZ : rm.minZ + r.nextInt(rm.maxZ - rm.minZ + 1);
                face = side == 0 ? net.minecraft.core.Direction.EAST : side == 1 ? net.minecraft.core.Direction.WEST
                        : side == 2 ? net.minecraft.core.Direction.SOUTH : net.minecraft.core.Direction.NORTH;
            } else if (side < 6) {
                if (!floor) {
                    continue;
                }
                // on the floor, only along the walls: the middle of a hall is for fighting in
                x = rm.minX + 1 + r.nextInt(Math.max(1, rm.maxX - rm.minX - 1));
                z = rm.minZ + 1 + r.nextInt(Math.max(1, rm.maxZ - rm.minZ - 1));
                y = y0 + 1;
                face = net.minecraft.core.Direction.UP;
                boolean edge = x - rm.minX <= 1 || rm.maxX - x <= 1 || z - rm.minZ <= 1 || rm.maxZ - z <= 1;
                if (!edge || (Math.abs(x - cx) <= 2 && Math.abs(z - cz) <= 2)) {
                    continue;
                }
            } else {
                x = rm.minX + r.nextInt(rm.maxX - rm.minX + 1);
                z = rm.minZ + r.nextInt(rm.maxZ - rm.minZ + 1);
                y = y1 - 1;
                face = net.minecraft.core.Direction.DOWN;
            }
            BlockPos p = new BlockPos(x, y, z);
            BlockPos behind = p.relative(face.getOpposite());
            if (nearDoor(rm, x, z, 2) || !level.getBlockState(p).isAir() || !level.getFluidState(behind).isEmpty()
                    || !level.getBlockState(behind).isFaceSturdy(level, behind, face)) {
                continue;
            }
            level.setBlock(p, cluster.setValue(net.minecraft.world.level.block.AmethystClusterBlock.FACING, face), 2);
            placed++;
            lastCrystals++;
        }
    }

    private static boolean nearDoor(Dungeon.Room rm, BlockPos p) {
        for (BlockPos s : rm.seals) {
            if (Math.abs(s.getX() - p.getX()) <= 2 && Math.abs(s.getZ() - p.getZ()) <= 2) {
                return true;
            }
        }
        return false;
    }
}
