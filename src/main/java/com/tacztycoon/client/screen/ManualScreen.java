package com.tacztycoon.client.screen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tacztycoon.TaczTycoon;
import com.tacztycoon.machine.MachineBlockEntity;
import com.tacztycoon.machine.MachineType;
import com.tacztycoon.multiblock.MultiblockStructure;
import com.tacztycoon.recipe.MachineRecipe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.common.crafting.IShapedRecipe;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The Tycoon Field Manual: a two-page book with a contents spread and one chapter per topic. Chapters come from
 * assets/tacztycoon/manual/&lt;language&gt;.json (written by tools/datagen.py): paragraphs, headings, rows of items,
 * crafting/machine recipes looked up live, and multiblock layer diagrams. Hover anything for its tooltip.
 */
public class ManualScreen extends Screen {
    private static final int W = 320;
    private static final int H = 206;
    private static final int PW = 136;
    private static final int PH = 166;
    private static final int TEXT = 0x3A2E20;
    private static final int HEAD = 0x7A1E12;
    private static final int ROW = 13;

    private static Manual manual;

    private int left;
    private int top;
    private int chapter = -1;
    private int spread;
    private final List<List<Piece>> pages = new ArrayList<>();
    private PageButton back;
    private PageButton forward;

    public ManualScreen() {
        super(Component.translatable("item.tacztycoon.tycoon_manual"));
    }

    /** Opens the manual (at a chapter id, or the contents). */
    public static void open(@Nullable String chapterId) {
        manual = null; // re-read: the language or a resource pack may have changed
        ManualScreen s = new ManualScreen();
        Minecraft.getInstance().setScreen(s);
        if (chapterId != null) {
            List<Chapter> cs = manual().chapters;
            for (int i = 0; i < cs.size(); i++) {
                if (cs.get(i).id.equals(chapterId)) {
                    s.openChapter(i);
                }
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ data
    private record Chapter(String id, String title, ItemStack icon, JsonArray blocks) {
    }

    private record Manual(String title, String subtitle, String intro, List<Chapter> chapters) {
    }

    private static Manual manual() {
        if (manual == null) {
            manual = load();
        }
        return manual;
    }

    private static Manual load() {
        Minecraft mc = Minecraft.getInstance();
        String lang = mc.getLanguageManager().getSelected();
        for (String code : new String[]{lang, "en_us"}) {
            Optional<Resource> res = mc.getResourceManager().getResource(TaczTycoon.id("manual/" + code + ".json"));
            if (res.isEmpty()) {
                continue;
            }
            try (Reader r = res.get().openAsReader()) {
                JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
                List<Chapter> cs = new ArrayList<>();
                for (JsonElement e : o.getAsJsonArray("chapters")) {
                    JsonObject c = e.getAsJsonObject();
                    cs.add(new Chapter(c.get("id").getAsString(), c.get("title").getAsString(), stack(c.get("icon").getAsString()),
                            c.getAsJsonArray("blocks")));
                }
                return new Manual(o.get("title").getAsString(), o.get("subtitle").getAsString(), o.get("intro").getAsString(), cs);
            } catch (Exception ex) {
                TaczTycoon.LOGGER.error("Could not read the Tycoon manual ({}): {}", code, ex.toString());
            }
        }
        return new Manual("Tycoon Field Manual", "", "The manual could not be loaded.", List.of());
    }

    /** Text with **bold** runs as a styled component (so line wrapping measures bold letters right). */
    static Component rich(String text) {
        net.minecraft.network.chat.MutableComponent out = Component.empty();
        String[] parts = text.split("\\*\\*", -1);
        for (int i = 0; i < parts.length; i++) {
            if (!parts[i].isEmpty()) {
                out.append(i % 2 == 1 ? Component.literal(parts[i]).withStyle(net.minecraft.ChatFormatting.BOLD) : Component.literal(parts[i]));
            }
        }
        return out;
    }

    /** "namespace:item" or "namespace:item{nbt}". */
    static ItemStack stack(String spec) {
        String id = spec;
        String nbt = null;
        int brace = spec.indexOf('{');
        if (brace > 0) {
            id = spec.substring(0, brace);
            nbt = spec.substring(brace);
        }
        Item item = ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(id));
        if (item == null) {
            return ItemStack.EMPTY;
        }
        ItemStack s = new ItemStack(item);
        if (nbt != null) {
            try {
                s.setTag(TagParser.parseTag(nbt));
            } catch (Exception ignored) {
                // show the plain item
            }
        }
        return s;
    }

    // ------------------------------------------------------------------------------------------------ screen
    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        back = addRenderableWidget(new PageButton(left + 18, top + H - 22, false, b -> flip(-1), true));
        forward = addRenderableWidget(new PageButton(left + W - 41, top + H - 22, true, b -> flip(1), true));
        addRenderableWidget(Button.builder(Component.translatable("gui.tacztycoon.manual.contents"), b -> {
            chapter = -1;
            spread = 0;
            updateButtons();
        }).bounds(left + W / 2 - 28, top + H - 22, 56, 16).build());
        if (chapter >= 0) {
            layout();
        }
        updateButtons();
    }

    private void openChapter(int i) {
        chapter = i;
        spread = 0;
        layout();
        updateButtons();
    }

    private void flip(int d) {
        if (chapter < 0) {
            return;
        }
        int spreads = Math.max(1, (pages.size() + 1) / 2);
        int next = spread + d;
        if (next < 0) {
            // before the first spread: the previous chapter's last spread, or the contents
            if (chapter > 0) {
                openChapter(chapter - 1);
                spread = Math.max(0, (pages.size() + 1) / 2 - 1);
            } else {
                chapter = -1;
            }
        } else if (next >= spreads) {
            if (chapter + 1 < manual().chapters.size()) {
                openChapter(chapter + 1);
            }
        } else {
            spread = next;
        }
        updateButtons();
    }

    private void updateButtons() {
        if (back == null) {
            return;
        }
        back.visible = chapter >= 0;
        forward.visible = chapter >= 0 && (chapter + 1 < manual().chapters.size() || spread + 1 < (pages.size() + 1) / 2);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        flip(delta > 0 ? -1 : 1);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 262) { // right
            flip(1);
            return true;
        }
        if (key == 263) { // left
            flip(-1);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (chapter < 0 && button == 0) {
            int idx = indexAt(mx, my);
            if (idx >= 0) {
                openChapter(idx);
                Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                        net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, 1.0F));
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    // ------------------------------------------------------------------------------------------------ drawing
    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        // cover, pages, spine
        g.fill(left - 4, top - 4, left + W + 4, top + H + 4, 0xFF3B2414);
        g.fill(left - 2, top - 2, left + W + 2, top + H + 2, 0xFF6B4226);
        g.fill(left, top, left + W / 2 - 1, top + H, 0xFFF3E9D2);
        g.fill(left + W / 2 + 1, top, left + W, top + H, 0xFFF3E9D2);
        g.fill(left + W / 2 - 1, top, left + W / 2 + 1, top + H, 0xFFC9B48E);
        g.fill(left + 6, top + 4, left + W / 2 - 6, top + 5, 0xFFD8C7A2);
        g.fill(left + W / 2 + 6, top + 4, left + W - 6, top + 5, 0xFFD8C7A2);
        ItemStack hover = ItemStack.EMPTY;
        if (chapter < 0) {
            hover = renderIndex(g, mx, my);
        } else {
            for (int side = 0; side < 2; side++) {
                int p = spread * 2 + side;
                if (p >= pages.size()) {
                    continue;
                }
                int x = side == 0 ? left + 14 : left + W / 2 + 10;
                int y = top + 12;
                for (Piece piece : pages.get(p)) {
                    ItemStack h = piece.render(g, font, x, y, mx, my);
                    if (!h.isEmpty()) {
                        hover = h;
                    }
                    y += piece.height();
                }
                String num = String.valueOf(p + 1);
                g.drawString(font, num, x + PW / 2 - font.width(num) / 2, top + H - 14, 0x8A7A60, false);
            }
        }
        super.render(g, mx, my, pt);
        if (!hover.isEmpty()) {
            g.renderTooltip(font, hover, mx, my);
        }
    }

    private ItemStack renderIndex(GuiGraphics g, int mx, int my) {
        Manual m = manual();
        int x = left + 14;
        int y = top + 12;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(1.5F, 1.5F, 1.0F);
        g.drawString(font, m.title, 0, 0, HEAD, false);
        g.pose().popPose();
        y += 16;
        for (FormattedCharSequence line : font.split(Component.literal(m.subtitle), PW)) {
            g.drawString(font, line, x, y, 0x8A5A30, false);
            y += 10;
        }
        y += 4;
        for (FormattedCharSequence line : font.split(rich(m.intro), PW)) {
            g.drawString(font, line, x, y, TEXT, false);
            y += 10;
        }
        ItemStack hover = ItemStack.EMPTY;
        int hovered = indexAt(mx, my);
        List<int[]> rows = indexRows();
        for (int i = 0; i < rows.size(); i++) {
            int[] r = rows.get(i);
            Chapter c = m.chapters.get(i);
            int rh = rowH();
            if (i == hovered) {
                g.fill(r[0] - 2, r[1] - 1, r[0] + PW + 2, r[1] + rh - 1, 0x30A07040);
            }
            float iconScale = rh >= ROW ? 0.75F : 0.6F;
            float textScale = rh >= ROW ? 1.0F : 0.85F;
            g.pose().pushPose();
            g.pose().translate(r[0], r[1] - 1, 0);
            g.pose().scale(iconScale, iconScale, 1.0F);
            g.renderItem(c.icon, 0, 0);
            g.pose().popPose();
            String label = (i + 1) + ". " + c.title;
            int maxW = (int) ((PW - 16) / textScale);
            if (font.width(label) > maxW) {
                label = font.plainSubstrByWidth(label, maxW - font.width("...")) + "...";
            }
            g.pose().pushPose();
            g.pose().translate(r[0] + (rh >= ROW ? 15 : 12), r[1] + (rh >= ROW ? 2 : 1), 0);
            g.pose().scale(textScale, textScale, 1.0F);
            g.drawString(font, label, 0, 0, i == hovered ? HEAD : TEXT, false);
            g.pose().popPose();
        }
        return hover;
    }

    /** Row height on the contents spread: smaller rows when there are many chapters. */
    private int rowH() {
        return manual().chapters.size() > 18 ? 10 : ROW;
    }

    /** Where each chapter's row sits on the contents spread: under the intro on the left page, then the right page. */
    private List<int[]> indexRows() {
        Manual m = manual();
        int introLines = font.split(Component.literal(m.subtitle), PW).size() + font.split(Component.literal(m.intro), PW).size();
        int y0 = top + 12 + 16 + introLines * 10 + 12;
        List<int[]> rows = new ArrayList<>();
        int x = left + 14;
        int y = y0;
        int rh = rowH();
        for (int i = 0; i < m.chapters.size(); i++) {
            if (y + rh > top + 12 + PH && x == left + 14) {
                x = left + W / 2 + 10;
                y = top + 12;
            }
            rows.add(new int[]{x, y});
            y += rh;
        }
        return rows;
    }

    private int indexAt(double mx, double my) {
        List<int[]> rows = indexRows();
        for (int i = 0; i < rows.size(); i++) {
            int[] r = rows.get(i);
            if (mx >= r[0] - 2 && mx < r[0] + PW && my >= r[1] - 1 && my < r[1] + rowH() - 1) {
                return i;
            }
        }
        return -1;
    }

    // ------------------------------------------------------------------------------------------------ layout
    private void layout() {
        pages.clear();
        Chapter c = manual().chapters.get(chapter);
        List<Piece> flat = new ArrayList<>();
        flat.add(new Title(c.title, c.icon));
        for (JsonElement e : c.blocks) {
            JsonObject b = e.getAsJsonObject();
            String type = b.get("type").getAsString();
            switch (type) {
                case "heading" -> flat.add(new Heading(b.get("text").getAsString()));
                case "text" -> {
                    for (FormattedCharSequence line : font.split(rich(b.get("text").getAsString()), PW)) {
                        flat.add(new Line(line));
                    }
                    flat.add(new Gap(4));
                }
                case "items" -> {
                    List<ItemStack> items = new ArrayList<>();
                    for (JsonElement i : b.getAsJsonArray("items")) {
                        ItemStack s = stack(i.getAsString());
                        if (!s.isEmpty()) {
                            items.add(s);
                        }
                    }
                    int per = PW / 18;
                    for (int i = 0; i < items.size(); i += per) {
                        flat.add(new Items(items.subList(i, Math.min(items.size(), i + per))));
                    }
                    flat.add(new Gap(2));
                }
                case "recipe" -> {
                    Piece r = RecipePiece.of(stack(b.get("item").getAsString()));
                    if (r != null) {
                        flat.add(r);
                    }
                }
                case "multiblock" -> flat.add(new Multiblock(stack(b.get("core").getAsString())));
                case "page" -> flat.add(new PageBreak());
                default -> {
                }
            }
        }
        List<Piece> page = new ArrayList<>();
        int used = 0;
        for (Piece p : flat) {
            if (p instanceof PageBreak) {
                if (!page.isEmpty()) {
                    pages.add(page);
                    page = new ArrayList<>();
                    used = 0;
                }
                continue;
            }
            if (used + p.height() > PH && !page.isEmpty()) {
                pages.add(page);
                page = new ArrayList<>();
                used = 0;
                if (p instanceof Gap) {
                    continue;
                }
            }
            // keep a heading with what follows it
            page.add(p);
            used += p.height();
        }
        if (!page.isEmpty()) {
            pages.add(page);
        }
        // a heading stranded at the bottom of a page moves over
        for (int i = 0; i + 1 < pages.size(); i++) {
            List<Piece> pg = pages.get(i);
            if (pg.size() > 1 && pg.get(pg.size() - 1) instanceof Heading h) {
                pg.remove(pg.size() - 1);
                pages.get(i + 1).add(0, h);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ pieces
    private interface Piece {
        int height();

        /** Draws at (x, y); returns the item under the mouse, if any. */
        ItemStack render(GuiGraphics g, Font font, int x, int y, int mx, int my);
    }

    private static boolean over(int mx, int my, int x, int y, int size) {
        return mx >= x && mx < x + size && my >= y && my < y + size;
    }

    private static ItemStack drawIcon(GuiGraphics g, ItemStack s, int x, int y, int mx, int my) {
        g.renderItem(s, x, y);
        return over(mx, my, x, y, 16) ? s : ItemStack.EMPTY;
    }

    private static void slot(GuiGraphics g, int x, int y) {
        g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF8B7A5C);
        g.fill(x, y, x + 17, y + 17, 0xFFFFF8E6);
        g.fill(x, y, x + 16, y + 16, 0xFFD9CBAA);
    }

    private record PageBreak() implements Piece {
        public int height() {
            return 0;
        }

        public ItemStack render(GuiGraphics g, Font f, int x, int y, int mx, int my) {
            return ItemStack.EMPTY;
        }
    }

    private record Gap(int h) implements Piece {
        public int height() {
            return h;
        }

        public ItemStack render(GuiGraphics g, Font f, int x, int y, int mx, int my) {
            return ItemStack.EMPTY;
        }
    }

    private record Title(String text, ItemStack icon) implements Piece {
        public int height() {
            return 22;
        }

        public ItemStack render(GuiGraphics g, Font f, int x, int y, int mx, int my) {
            ItemStack h = drawIcon(g, icon, x, y, mx, my);
            g.drawString(f, Component.literal(text).withStyle(net.minecraft.ChatFormatting.BOLD), x + 20, y + 4, HEAD, false);
            g.fill(x, y + 18, x + PW, y + 19, 0xFFB89A6A);
            return h;
        }
    }

    private record Heading(String text) implements Piece {
        public int height() {
            return 14;
        }

        public ItemStack render(GuiGraphics g, Font f, int x, int y, int mx, int my) {
            g.drawString(f, Component.literal(text).withStyle(net.minecraft.ChatFormatting.BOLD), x, y + 3, HEAD, false);
            return ItemStack.EMPTY;
        }
    }

    private record Line(FormattedCharSequence line) implements Piece {
        public int height() {
            return 10;
        }

        public ItemStack render(GuiGraphics g, Font f, int x, int y, int mx, int my) {
            g.drawString(f, line, x, y, TEXT, false);
            return ItemStack.EMPTY;
        }
    }

    private record Items(List<ItemStack> items) implements Piece {
        public int height() {
            return 19;
        }

        public ItemStack render(GuiGraphics g, Font f, int x, int y, int mx, int my) {
            ItemStack hover = ItemStack.EMPTY;
            for (int i = 0; i < items.size(); i++) {
                ItemStack h = drawIcon(g, items.get(i), x + i * 18 + 1, y + 1, mx, my);
                if (!h.isEmpty()) {
                    hover = h;
                }
            }
            return hover;
        }
    }

    /** A crafting-table recipe (3x3 grid) or a machine recipe (inputs, machine, result) for an item, cycling through options. */
    private record RecipePiece(List<Ingredient> grid, int width, ItemStack machine, ItemStack result) implements Piece {
        @Nullable
        static RecipePiece of(ItemStack target) {
            Minecraft mc = Minecraft.getInstance();
            if (target.isEmpty() || mc.level == null) {
                return null;
            }
            RecipeManager rm = mc.level.getRecipeManager();
            RegistryAccess ra = mc.level.registryAccess();
            for (CraftingRecipe r : rm.getAllRecipesFor(RecipeType.CRAFTING)) {
                ItemStack out = r.getResultItem(ra);
                if (!out.isEmpty() && out.is(target.getItem())) {
                    int w = r instanceof IShapedRecipe<?> sr ? sr.getRecipeWidth() : 3;
                    return new RecipePiece(r.getIngredients(), w, ItemStack.EMPTY, out);
                }
            }
            for (MachineType t : MachineType.values()) {
                for (MachineRecipe r : MachineBlockEntity.recipesFor(rm, t)) {
                    if (r.result().is(target.getItem())) {
                        List<Ingredient> ins = new ArrayList<>();
                        for (MachineRecipe.Input in : r.inputs()) {
                            ins.add(in.ingredient());
                        }
                        return new RecipePiece(ins, 3, stack(TaczTycoon.MODID + ":" + t.id()), r.result());
                    }
                }
            }
            return null;
        }

        public int height() {
            return grid.size() > 6 || machine.isEmpty() ? 60 : 42;
        }

        public ItemStack render(GuiGraphics g, Font f, int x, int y, int mx, int my) {
            ItemStack hover = ItemStack.EMPTY;
            long t = System.currentTimeMillis() / 1000;
            int x0 = x + 4;
            int y0 = y + 2;
            int rows = machine.isEmpty() ? 3 : Math.max(1, (grid.size() + 2) / 3);
            for (int i = 0; i < (machine.isEmpty() ? 9 : rows * 3); i++) {
                int cx = x0 + (i % 3) * 18;
                int cy = y0 + (i / 3) * 18;
                slot(g, cx, cy);
                int gi = machine.isEmpty() ? (i % 3 < width ? (i / 3) * width + i % 3 : -1) : i;
                if (gi >= 0 && gi < grid.size()) {
                    ItemStack[] opts = grid.get(gi).getItems();
                    if (opts.length > 0) {
                        ItemStack h = drawIcon(g, opts[(int) (t % opts.length)], cx, cy, mx, my);
                        if (!h.isEmpty()) {
                            hover = h;
                        }
                    }
                }
            }
            int ax = x0 + 58;
            int ay = y0 + (machine.isEmpty() ? 19 : rows * 9 - 7);
            if (!machine.isEmpty()) {
                ItemStack h = drawIcon(g, machine, ax + 2, ay - 16, mx, my);
                if (!h.isEmpty()) {
                    hover = h;
                }
            }
            g.fill(ax, ay + 6, ax + 16, ay + 9, 0xFF8B7A5C);
            g.fill(ax + 16, ay + 3, ax + 18, ay + 12, 0xFF8B7A5C);
            g.fill(ax + 18, ay + 5, ax + 20, ay + 10, 0xFF8B7A5C);
            slot(g, ax + 26, ay - 1);
            ItemStack h = drawIcon(g, result, ax + 26, ay - 1, mx, my);
            g.renderItemDecorations(f, result, ax + 26, ay - 1);
            return h.isEmpty() ? hover : h;
        }
    }

    /** The three layers of a multiblock frame with the given machine in the middle. */
    private record Multiblock(ItemStack core) implements Piece {
        public int height() {
            return 66;
        }

        public ItemStack render(GuiGraphics g, Font f, int x, int y, int mx, int my) {
            ItemStack hover = ItemStack.EMPTY;
            String[] names = {"gui.tacztycoon.manual.layer_top", "gui.tacztycoon.manual.layer_middle", "gui.tacztycoon.manual.layer_bottom"};
            int[] dys = {1, 0, -1};
            for (int layer = 0; layer < 3; layer++) {
                int lx = x + layer * 46;
                int ly = y + 10;
                Component label = Component.translatable(names[layer]);
                g.pose().pushPose();
                g.pose().translate(lx, y + 1, 0);
                g.pose().scale(0.75F, 0.75F, 1.0F);
                g.drawString(f, label, 0, 0, 0x8A5A30, false);
                g.pose().popPose();
                for (int dz = -1; dz <= 1; dz++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        MultiblockStructure.Slot s = MultiblockStructure.slotAt(dx, dys[layer], dz);
                        ItemStack it = s == MultiblockStructure.Slot.MACHINE ? core : new ItemStack(MultiblockStructure.blockFor(s));
                        int cx = lx + (dx + 1) * 14;
                        int cy = ly + (dz + 1) * 14;
                        g.fill(cx - 1, cy - 1, cx + 13, cy + 13, 0x40000000);
                        g.pose().pushPose();
                        g.pose().translate(cx, cy, 0);
                        g.pose().scale(0.75F, 0.75F, 1.0F);
                        g.renderItem(it, 0, 0);
                        g.pose().popPose();
                        if (mx >= cx && mx < cx + 12 && my >= cy && my < cy + 12) {
                            hover = it;
                        }
                    }
                }
            }
            g.pose().pushPose();
            g.pose().translate(x, y + 54, 0);
            g.pose().scale(0.75F, 0.75F, 1.0F);
            g.drawString(f, Component.translatable("gui.tacztycoon.manual.front"), 0, 0, 0x8A5A30, false);
            g.pose().popPose();
            return hover;
        }
    }
}
