package com.dusklegion.gate;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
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
                         BlockState[] deco, boolean webs) {
    }

    private static BlockState[] s(Block... b) {
        BlockState[] out = new BlockState[b.length];
        for (int i = 0; i < b.length; i++) {
            out[i] = b[i].defaultBlockState();
        }
        return out;
    }

    private static Theme theme(GateTier t) {
        BlockState lantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState soul = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState bars = Blocks.IRON_BARS.defaultBlockState();
        return switch (t) {
            case PALE -> new Theme(s(Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS,
                    Blocks.ANDESITE), s(Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS),
                    Blocks.POLISHED_ANDESITE.defaultBlockState(), lantern, Blocks.SEA_LANTERN.defaultBlockState(), bars,
                    s(Blocks.BONE_BLOCK, Blocks.MOSSY_COBBLESTONE, Blocks.CHAIN), true);
            case AMBER -> new Theme(s(Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.ORANGE_TERRACOTTA),
                    s(Blocks.CUT_SANDSTONE, Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.CHISELED_SANDSTONE),
                    Blocks.CUT_RED_SANDSTONE.defaultBlockState(), lantern, Blocks.GLOWSTONE.defaultBlockState(), bars,
                    s(Blocks.BONE_BLOCK, Blocks.TERRACOTTA, Blocks.DECORATED_POT), false);
            case CRIMSON -> new Theme(s(Blocks.NETHER_BRICKS, Blocks.RED_NETHER_BRICKS, Blocks.CRACKED_NETHER_BRICKS, Blocks.NETHER_BRICKS),
                    s(Blocks.RED_NETHER_BRICKS, Blocks.NETHER_BRICKS, Blocks.RED_NETHER_BRICKS),
                    Blocks.STRIPPED_CRIMSON_STEM.defaultBlockState(), Blocks.SHROOMLIGHT.defaultBlockState(), Blocks.SHROOMLIGHT.defaultBlockState(), bars,
                    s(Blocks.NETHER_WART_BLOCK, Blocks.CHAIN, Blocks.CRIMSON_ROOTS), false);
            case VIOLET -> new Theme(s(Blocks.PURPUR_BLOCK, Blocks.END_STONE_BRICKS, Blocks.PURPUR_BLOCK, Blocks.AMETHYST_BLOCK),
                    s(Blocks.PURPUR_BLOCK, Blocks.END_STONE_BRICKS, Blocks.PURPUR_BLOCK),
                    Blocks.PURPUR_PILLAR.defaultBlockState(), Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(), Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(),
                    bars, s(Blocks.AMETHYST_CLUSTER, Blocks.CRYING_OBSIDIAN, Blocks.CHAIN), false);
            case BLACK -> new Theme(s(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, Blocks.DEEPSLATE_TILES,
                    Blocks.POLISHED_BLACKSTONE_BRICKS), s(Blocks.DEEPSLATE_TILES, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_DEEPSLATE_TILES),
                    Blocks.OBSIDIAN.defaultBlockState(), soul, Blocks.CRYING_OBSIDIAN.defaultBlockState(), bars,
                    s(Blocks.SCULK, Blocks.GILDED_BLACKSTONE, Blocks.CHAIN), true);
        };
    }

    public static BlockState seal(GateTier t) {
        return theme(t).seal();
    }

    /** Lay the dungeon out and build it. */
    public static void build(ServerLevel level, Dungeon d) {
        RandomSource r = RandomSource.create(d.seed);
        Theme th = theme(d.tier);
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
                hx = 9;
                hz = 9;
                h = 10;
                room.master = true;
            } else {
                hx = 5 + r.nextInt(3);
                hz = 5 + r.nextInt(3);
                h = 6;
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
            corridor(level, d.rooms.get(i), d.rooms.get(i + 1), cells.get(i), cells.get(i + 1), th);
        }
        for (Dungeon.Room room : d.rooms) {
            decorate(level, room, th, r);
        }
        assignHalls(level, d, r);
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
            halls.add(i);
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
                boolean wall = x < rm.minX || x > rm.maxX || z < rm.minZ || z > rm.maxZ;
                set(level, x, y0, z, pick(th.floor(), r));
                set(level, x, y1, z, pick(th.wall(), r));
                for (int y = y0 + 1; y < y1; y++) {
                    set(level, x, y, z, wall ? pick(th.wall(), r) : Blocks.AIR.defaultBlockState());
                }
            }
        }
        int hx = (rm.maxX - rm.minX) / 2, hz = (rm.maxZ - rm.minZ) / 2;
        if (hx >= 6 && hz >= 6) {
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

    /** A corridor three wide and three high from one room's wall to the next, its two doorways opened. */
    private static void corridor(ServerLevel level, Dungeon.Room a, Dungeon.Room b, int[] ca, int[] cb, Theme th) {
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
        }
    }

    /** A little ruin: rubble and bones by the walls, webs in the corners (kept clear of the doorways). */
    private static void decorate(ServerLevel level, Dungeon.Room rm, Theme th, RandomSource r) {
        if (rm.start) {
            return;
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

    private static boolean nearDoor(Dungeon.Room rm, BlockPos p) {
        for (BlockPos s : rm.seals) {
            if (Math.abs(s.getX() - p.getX()) <= 2 && Math.abs(s.getZ() - p.getZ()) <= 2) {
                return true;
            }
        }
        return false;
    }
}
