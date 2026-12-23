package com.donotwasteyourlives.client.config;

import com.donotwasteyourlives.HudConfig;
import com.donotwasteyourlives.LivesConfig;
import com.donotwasteyourlives.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The mod's settings screen (Mods menu -> Do Not Waste Your Lives -> Config). Works without a world. Client only.
 * Layout: header on top, categories on the left (tabs on top when the screen is narrow), the current page on the right and the actions
 * in a footer that never scrolls. Each category is a {@link ConfigPage} that keeps its own edited values; nothing is written before Apply.
 */
public class ConfigScreen extends Screen {
    private static final String K = ConfigPage.K;
    private static final int HEADER = 24;
    private static final int FOOTER = 28;
    private static final int SIDE_W = 104;
    private static final int NARROW = 430;

    private final Screen parent;
    private final List<ConfigPage> pages = new ArrayList<>();
    private final List<ItemStack> icons = new ArrayList<>();
    private final StructuresPage structures;
    private final LivesPage lives;
    private final HeartsPage hearts;
    private final InterfacePage hud;
    private int current;
    private long savedAt = -1;
    private boolean narrow;
    private Button applyButton, cancelButton, defaultsButton;
    private boolean applyShowsError;

    public ConfigScreen(Screen parent) {
        super(Component.translatable(K + "title"));
        this.parent = parent;
        structures = page(StructuresPage::new, new ItemStack(Items.FILLED_MAP));
        lives = page(LivesPage::new, new ItemStack(Items.TOTEM_OF_UNDYING));
        hearts = page(HeartsPage::new, new ItemStack(ModItems.BEATING_HEART.get()));
        hud = page(InterfacePage::new, new ItemStack(Items.PAINTING));
    }

    private <P extends ConfigPage> P page(Function<ConfigScreen, P> factory, ItemStack icon) {
        P p = factory.apply(this);
        pages.add(p);
        icons.add(icon);
        return p;
    }

    // ---------------------------------------------------------------- pages and state

    public List<ConfigPage> pages() {
        return pages;
    }

    public ConfigPage currentPage() {
        return pages.get(current);
    }

    public StructuresPage structures() {
        return structures;
    }

    public LivesPage lives() {
        return lives;
    }

    public HeartsPage hearts() {
        return hearts;
    }

    public InterfacePage hud() {
        return hud;
    }

    public void select(ConfigPage page) {
        int i = pages.indexOf(page);
        if (i >= 0 && i != current) {
            current = i;
            rebuildWidgets();
        }
    }

    /** Any page differs from the files or has an invalid field (decides whether leaving asks "Discard changes?"). */
    public boolean hasChanges() {
        return pages.stream().anyMatch(ConfigPage::hasChanges);
    }

    public boolean isValid() {
        return pages.stream().allMatch(ConfigPage::isValid);
    }

    /** Called by a page after every edit. */
    void pageChanged() {
        updateButtons();
    }

    /** Pages register their widgets for input only: they draw them themselves, inside their scissor. */
    void addPageWidget(AbstractWidget widget) {
        addWidget(widget);
    }

    /**
     * The Apply button. Lowering the maximum lives while this computer runs the world (singleplayer or a LAN world it hosts) cuts the lives of
     * players who hold more at once, and raising it again does not give them back: that needs a confirmation. A client connected to another
     * server only changes its own file, so it is not asked.
     */
    public void requestApply() {
        if (!isValid()) {
            return;
        }
        if (lives.lowersMax() && minecraft.getSingleplayerServer() != null) {
            minecraft.setScreen(new ConfirmScreen(yes -> {
                    minecraft.setScreen(this);
                    if (yes) {
                        apply();
                    }
                },
                Component.translatable(K + "lower.title"),
                lives.pendingMax() == 1 ? Component.translatable(K + "lower.message.one", lives.savedMax())
                    : Component.translatable(K + "lower.message", lives.pendingMax(), lives.savedMax()),
                Component.translatable(K + "lower.yes", lives.pendingMax()), Component.translatable(K + "discard.no")));
            return;
        }
        apply();
    }

    /** Writes every edited value to its file (common and client), only when every page is valid. Untouched keys are not rewritten. */
    public void apply() {
        if (!isValid()) {
            return;
        }
        boolean common = false, client = false;
        for (ConfigPage p : pages) {
            if (p.apply()) {
                if (p.serverSide()) {
                    common = true;
                } else {
                    client = true;
                }
            }
        }
        if (common) {
            LivesConfig.save();
        }
        if (client) {
            HudConfig.saveFile();
        }
        pages.forEach(ConfigPage::markSaved);
        savedAt = Util.getMillis();
        updateButtons();
    }

    @Override
    public void onClose() {
        if (!hasChanges()) {
            minecraft.setScreen(parent);
            return;
        }
        minecraft.setScreen(new ConfirmScreen(discard -> minecraft.setScreen(discard ? parent : this),
            Component.translatable(K + "discard.title"), Component.translatable(K + "discard.message"),
            Component.translatable(K + "discard.yes"), Component.translatable(K + "discard.no")));
    }

    @Override
    public void removed() {
        pages.forEach(ConfigPage::removed);
    }

    private void updateButtons() {
        if (applyButton == null) {
            return;
        }
        boolean differs = pages.stream().anyMatch(p -> p.isValid() && p.hasChanges());
        applyButton.active = isValid() && differs;
        if (applyShowsError == isValid()) { // the tooltip changes only when the validity does, or its delay would restart
            applyShowsError = !isValid();
            applyButton.setTooltip(Tooltip.create(Component.translatable(K + (applyShowsError ? "status.invalid" : "apply.tooltip"))));
        }
        cancelButton.setMessage(hasChanges() ? CommonComponents.GUI_CANCEL : CommonComponents.GUI_BACK);
        defaultsButton.active = !currentPage().isDefault();
    }

    // ---------------------------------------------------------------- Structures accessors (kept for the smoke test)

    public int pendingLab() {
        return structures.pendingLab();
    }

    public int pendingBunker() {
        return structures.pendingBunker();
    }

    public int zoom() {
        return structures.zoom();
    }

    public RarityMap map() {
        return structures.map();
    }

    public int mapWidth() {
        return structures.mapSize();
    }

    public int mapHeight() {
        return structures.mapSize();
    }

    public void setZoom(int z) {
        structures.setZoom(z);
    }

    public void setLayers(boolean labs, boolean bunkers) {
        structures.setLayers(labs, bunkers);
    }

    public EditBox labBox() {
        return structures.lab().box();
    }

    public EditBox bunkerBox() {
        return structures.bunker().box();
    }

    public AbstractSliderButton labSlider() {
        return structures.lab().slider();
    }

    public Button applyButton() {
        return applyButton;
    }

    public Button defaultsButton() {
        return defaultsButton;
    }

    public Button cancelButton() {
        return cancelButton;
    }

    // ---------------------------------------------------------------- widgets and layout

    @Override
    protected void init() {
        narrow = width < NARROW;
        applyShowsError = false;

        int tabW = (width - 16 - 4 * (pages.size() - 1)) / pages.size();
        for (int i = 0; i < pages.size(); i++) {
            ConfigPage p = pages.get(i);
            CategoryButton b = new CategoryButton(p, icons.get(i), i == current);
            b.setTooltip(Tooltip.create(Component.translatable(K + "category." + p.id() + ".tooltip")));
            if (narrow) {
                b.setRectangle(tabW, 18, 8 + i * (tabW + 4), HEADER + 4);
            } else {
                b.setRectangle(SIDE_W - 12, 22, 14, HEADER + 14 + i * 26);
            }
            addRenderableWidget(b);
        }

        int fy = height - FOOTER + 5;
        int bw = Math.min(80, (width - 32) / 4);
        defaultsButton = addRenderableWidget(Button.builder(Component.translatable(K + "defaults"), b -> {
                currentPage().restoreDefaults();
                updateButtons();
            })
            .bounds(8, fy, Math.min(110, (width - 32) / 3), 20).tooltip(Tooltip.create(Component.translatable(K + "defaults.tooltip"))).build());
        cancelButton = addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose())
            .bounds(width - 8 - bw * 2 - 4, fy, bw, 20).tooltip(Tooltip.create(Component.translatable(K + "cancel.tooltip"))).build());
        applyButton = addRenderableWidget(Button.builder(Component.translatable(K + "apply"), b -> requestApply())
            .bounds(width - 8 - bw, fy, bw, 20).tooltip(Tooltip.create(Component.translatable(K + "apply.tooltip"))).build());

        int cx = narrow ? 8 : SIDE_W + 10;
        int cy = narrow ? HEADER + 28 : HEADER + 8;
        currentPage().init(cx, cy, width - cx - 10, height - FOOTER - 6 - cy);
        updateButtons();
    }

    // ---------------------------------------------------------------- input (the page first: scrolling, dragging in a preview)

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        return currentPage().mouseScrolled(mx, my, sy) || super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        return super.mouseClicked(mx, my, button) || currentPage().mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        return currentPage().mouseDragged(mx, my, button) || super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        boolean page = currentPage().mouseReleased(mx, my, button);
        return super.mouseReleased(mx, my, button) || page;
    }

    // ---------------------------------------------------------------- drawing

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, PanelStyle.BACKGROUND);
        PanelStyle.plate(g, 0, 0, width, HEADER, PanelStyle.PANEL);
        g.fill(2, HEADER - 3, width - 2, HEADER - 2, PanelStyle.RED);
        PanelStyle.plate(g, 0, height - FOOTER, width, FOOTER, PanelStyle.PANEL);
        g.fill(2, height - FOOTER + 2, width - 2, height - FOOTER + 3, PanelStyle.RED);
        if (!narrow) {
            PanelStyle.plate(g, 4, HEADER + 4, SIDE_W, height - HEADER - FOOTER - 8, PanelStyle.PANEL_DARK);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        PanelStyle.led(g, 8, 9, true, Util.getMillis());
        g.drawString(font, title, 18, 8, PanelStyle.TEXT, true);
        Component section = Component.translatable(K + (currentPage().serverSide() ? "scope.server" : "scope.client"), currentPage().title());
        if (font.width(title) + font.width(section) + 40 < width) {
            g.drawString(font, section, width - font.width(section) - 10, 8, PanelStyle.TEXT_DIM, false);
        }
        drawStatus(g);
        currentPage().render(g, mouseX, mouseY, partialTick);
    }

    private void drawStatus(GuiGraphics g) {
        Component status;
        int color;
        if (!isValid()) {
            status = Component.translatable(K + "status.invalid");
            color = PanelStyle.TEXT_ERROR;
        } else if (hasChanges()) {
            status = Component.translatable(K + "status.pending");
            color = 0xFFE8C26A;
        } else if (savedAt >= 0 && Util.getMillis() - savedAt < 4000) {
            status = Component.translatable(K + "status.saved");
            color = PanelStyle.TEXT_OK;
        } else {
            return;
        }
        int left = defaultsButton.getX() + defaultsButton.getWidth() + 6;
        int right = cancelButton.getX() - 6;
        // one line, or two when the gap between the buttons is small; if even that does not fit, the Apply tooltip says it
        int room = right - left;
        for (String word : status.getString().split(" ")) {
            if (font.width(word) > room) {
                return;
            }
        }
        List<FormattedCharSequence> lines = font.split(status, room);
        if (lines.size() > 2) {
            return;
        }
        int y = height - FOOTER + (lines.size() == 1 ? 11 : 6);
        for (FormattedCharSequence line : lines) {
            g.drawString(font, line, left + (room - font.width(line)) / 2, y, color, false);
            y += 10;
        }
    }

    // ---------------------------------------------------------------- category button

    /**
     * A category entry: item icon and name; the selected one has a red bar and a lighter plate. A page with unsaved or invalid edits shows
     * a small dot. When the name does not fit (narrow tabs), only the icon is drawn; the tooltip still gives the name.
     */
    private final class CategoryButton extends AbstractButton {
        private final ConfigPage page;
        private final ItemStack icon;
        private final boolean selected;

        CategoryButton(ConfigPage page, ItemStack icon, boolean selected) {
            super(0, 0, 80, 20, page.title());
            this.page = page;
            this.icon = icon;
            this.selected = selected;
        }

        @Override
        public void onPress() {
            select(page);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            int bg = selected ? (isHoveredOrFocused() ? 0xFF3A2224 : 0xFF2C1E20) : (isHoveredOrFocused() ? 0xFF2A2C30 : 0xFF1C1D20);
            g.fill(x, y, x + w, y + h, bg);
            if (selected) {
                g.fill(x, y, x + 2, y + h, PanelStyle.RED_BRIGHT);
            }
            if (isFocused()) {
                g.renderOutline(x, y, w, h, 0xFFFFFFFF);
            }
            float scale = h < 20 ? 0.75f : 1f;
            int iconW = (int) (16 * scale);
            var font = Minecraft.getInstance().font;
            boolean text = font.width(getMessage()) + iconW + 10 <= w;
            int ix = text ? x + 4 : x + (w - iconW) / 2;
            g.pose().pushPose();
            g.pose().translate(ix, y + (h - 16 * scale) / 2f, 0);
            g.pose().scale(scale, scale, 1);
            g.renderItem(icon, 0, 0);
            g.pose().popPose();
            if (text) {
                g.drawString(font, getMessage(), x + 6 + iconW, y + (h - 8) / 2, selected ? PanelStyle.TEXT : PanelStyle.TEXT_DIM, true);
            }
            if (page.hasChanges()) {
                g.fill(x + w - 5, y + 2, x + w - 2, y + 5, page.isValid() ? 0xFFE8C26A : PanelStyle.TEXT_ERROR);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }
    }
}
