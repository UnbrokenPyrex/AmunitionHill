package com.tacztycoon.registry;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.compat.TaczCompat;
import com.tacztycoon.enchant.GunEnchantments;
import com.tacztycoon.item.BlueprintItem;
import com.tacztycoon.item.TinkeredPartItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraftforge.fml.ModList;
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
                    if (path.startsWith("incomplete_") || path.equals("blueprint")) {
                        return;
                    }
                    boolean tinkersOnly = path.endsWith("_cast") || (entry.get() instanceof TinkeredPartItem part
                            && com.tacztycoon.gunmod.GunParts.TINKERS.contains(part.material()));
                    if (tinkersOnly && !ModList.get().isLoaded("tconstruct")) {
                        return; // Tinkers' Construct casts and parts
                    }
                    output.accept(entry.get());
                });
                for (String[] gun : GeneratedItems.BLUEPRINTS) {
                    ResourceLocation id = ResourceLocation.tryParse(gun[0]);
                    if (id != null && TaczCompat.clientGunExists(id)) {
                        output.accept(BlueprintItem.of(gun[0], Integer.parseInt(gun[1])));
                    }
                }
                for (RegistryObject<Enchantment> ench : GunEnchantments.ENCHANTMENTS.getEntries()) {
                    Enchantment e = ench.get();
                    output.accept(EnchantedBookItem.createForEnchantment(new EnchantmentInstance(e, e.getMaxLevel())));
                }
            })
            .build());

    private ModCreativeTabs() {
    }
}
