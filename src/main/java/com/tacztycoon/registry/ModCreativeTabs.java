package com.tacztycoon.registry;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.item.BlueprintItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, TaczTycoon.MODID);

    public static final RegistryObject<CreativeModeTab> MAIN = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.tacztycoon"))
            .icon(() -> new ItemStack(ModItems.byName("elite_receiver")))
            .displayItems((params, output) -> {
                ModItems.ITEMS.getEntries().forEach(entry -> {
                    String path = entry.getId().getPath();
                    if (!path.startsWith("incomplete_") && !path.equals("blueprint")) {
                        output.accept(entry.get());
                    }
                });
                for (String[] gun : GeneratedItems.BLUEPRINTS) {
                    output.accept(BlueprintItem.of(gun[0], Integer.parseInt(gun[1])));
                }
            })
            .build());

    private ModCreativeTabs() {
    }
}
