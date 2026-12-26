package com.tacztycoon.client;

import com.tacztycoon.TaczTycoon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * A pack that wants the old look ships config/tacztycoon-classic-look.txt (any text: a version of the request). The first
 * time the title screen shows (or a world is joined straight away) after that file appears or changes, the game's own
 * built-in Programmer Art resource pack
 * (Minecraft's textures from before 1.14) is switched on, above the mods' resources, once. A player who switches it off
 * again in Options keeps it off: what was applied is remembered in config/tacztycoon-classic-look-applied.txt. Without
 * the file nothing is touched.
 */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID, value = Dist.CLIENT)
public final class ClassicLook {
    /** The built-in pack's id; it was misspelt before 1.19.3. */
    private static final String[] PACKS = {"programmer_art", "programer_art"};
    private static boolean done;

    private ClassicLook() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (done || event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        boolean inWorld = mc.level != null && mc.player != null && mc.screen == null && mc.player.tickCount > 100;
        if (mc.options == null || mc.getOverlay() != null || !(mc.screen instanceof TitleScreen || inWorld)) {
            return;
        }
        done = true;
        Path want = FMLPaths.CONFIGDIR.get().resolve("tacztycoon-classic-look.txt");
        Path did = FMLPaths.CONFIGDIR.get().resolve("tacztycoon-classic-look-applied.txt");
        try {
            if (!Files.exists(want)) {
                return;
            }
            String id = Files.readString(want, StandardCharsets.UTF_8).trim();
            if (Files.exists(did) && Files.readString(did, StandardCharsets.UTF_8).trim().equals(id)) {
                return;
            }
            PackRepository repo = mc.getResourcePackRepository();
            String found = null;
            for (String p : PACKS) {
                if (repo.getPack(p) != null) {
                    found = p;
                    break;
                }
            }
            if (found == null) {
                TaczTycoon.LOGGER.warn("TaCZ Tycoon: the classic look was asked for, but this game has no Programmer Art pack ({})",
                        repo.getAvailableIds());
                return;
            }
            final String pack = found;
            Files.writeString(did, id + "\n", StandardCharsets.UTF_8);
            if (repo.getSelectedIds().contains(pack)) {
                TaczTycoon.LOGGER.info("TaCZ Tycoon: classic look: Programmer Art is already on");
                return;
            }
            List<String> ids = new ArrayList<>(repo.getSelectedIds());
            ids.add(pack);
            repo.setSelected(ids);
            TaczTycoon.LOGGER.info("TaCZ Tycoon: classic look: switching on Programmer Art ({})", ids);
            mc.options.updateResourcePacks(repo);
        } catch (IOException | RuntimeException e) {
            TaczTycoon.LOGGER.warn("TaCZ Tycoon: could not apply the classic look: {}", e.toString());
        }
    }
}
