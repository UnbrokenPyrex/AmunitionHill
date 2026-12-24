package com.dusklegion.item;

import com.dusklegion.beast.BeastKind;
import com.dusklegion.gate.GateType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * A trophy from one of the gates' beasts. The Tycoon market buys it; held in the off hand, it tunes a Gate Compass to the
 * kinds of gate its beast comes from.
 */
public class TrophyItem extends Item {
    public final BeastKind from;

    public TrophyItem(BeastKind from, Properties props) {
        super(props);
        this.from = from;
    }

    /** The kinds of gate whose halls hold a beast that leaves this trophy. */
    public List<GateType> gates() {
        List<GateType> out = new ArrayList<>();
        for (GateType t : GateType.values()) {
            for (String b : t.beasts) {
                BeastKind k = BeastKind.byId(b);
                if (k != null && k.trophy.equals(from.trophy) && !out.contains(t)) {
                    out.add(t);
                }
            }
        }
        return out;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tip.add(Component.translatable("item.dusklegion.trophy.from", Component.translatable("entity.dusklegion." + from.id))
                .withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("item.dusklegion.trophy.compass").withStyle(ChatFormatting.DARK_AQUA));
        for (GateType t : gates()) {
            tip.add(Component.literal("  \u25C6 ").withStyle(st -> st.withColor(t.fog | 0x303030))
                    .append(Component.translatable(t.langKey()).withStyle(ChatFormatting.GRAY)));
        }
    }
}
