package betelgeise.hack.clickGui;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import betelgeise.hack.b;
import betelgeise.hack.module.Category;
import betelgeise.hack.module.Module;
import betelgeise.hack.settings.Setting;
import betelgeise.hack.settings.impl.BooleanSetting;
import betelgeise.hack.settings.impl.ModeSetting;
import betelgeise.hack.settings.impl.MultipleBoolSetting;
import betelgeise.hack.settings.impl.NumberSetting;
import betelgeise.hack.utils.BlurUtil;
import betelgeise.hack.utils.ColorUtil;
import betelgeise.hack.utils.GlowUtil;
import betelgeise.hack.utils.IMinecraft;
import betelgeise.hack.utils.KeyUtil;
import betelgeise.hack.utils.MathUtil;
import betelgeise.hack.utils.RefractionUtil;
import betelgeise.hack.utils.RenderUtil;
import betelgeise.hack.utils.RoundedUtil;
import betelgeise.hack.utils.StencilUtil;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

public class ClickGui extends Screen implements IMinecraft {

    private final List<CategoryButton> categoryButtons = new ArrayList<>();
    private final List<ModuleComponent> moduleComponents = new ArrayList<>();
    private Category currentCategory;

    private final float guiWidth = 350;
    private final float guiHeight = 200;

    private static final float COL_GAP = 6f;
    private static final float SCROLL_SPEED = 18f;
    private static final float WINDOW_R = 14f;
    private static final int MAX_QUERY = 32;
    private static final int THEME_ALPHA = 255;
    private static final long SPIN_MS = 4000L;

    private float scrollOffset = 0f;
    private float scrollTarget = 0f;
    private float contentHeight = 0f;

    private String query = "";
    private boolean searchFocused = false;
    private float searchAnim = 0f;

    private int dragColor = -1;
    private int dragChannel = -1;

    public static final Theme[] THEMES = {
        new Theme("Amethyst", new Color(170, 0, 255), new Color(0, 0, 0)),
        new Theme("Blood",    new Color(255, 0, 0),   new Color(0, 0, 0)),
        new Theme("Police",   new Color(255, 0, 0),   new Color(0, 0, 255)),
        new Theme("Phoenix",  new Color(255, 255, 0), new Color(255, 0, 0)),
        new Theme("Lagoon",   new Color(0, 0, 255),   new Color(0, 255, 0)),
        new Theme("Toxic",    new Color(170, 0, 255), new Color(0, 255, 0)),
        new Theme("Diamond",  new Color(0, 255, 255), new Color(0, 120, 255)),
        new Theme("Custom",   new Color(255, 0, 255), new Color(0, 255, 255)),
    };

    private static final int CUSTOM_INDEX = THEMES.length - 1;

    public static int currentThemeIndex = 0;

    public static Theme getCurrentTheme() {
        return THEMES[currentThemeIndex];
    }

    private static float spin() {
        return (System.currentTimeMillis() % SPIN_MS) * 360f / SPIN_MS;
    }

    private static Color alpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
    }

    private static void gradient(GuiGraphics g, float x, float y, float width, float height, float radius,
                                 Color bottomLeft, Color topLeft, Color bottomRight, Color topRight) {
        g.flush();
        RoundedUtil.drawGradientRound(x, y, width, height, radius, bottomLeft, topLeft, bottomRight, topRight);
    }

    private static void rect(GuiGraphics g, float x, float y, float width, float height, float radius, Color color) {
        g.flush();
        RoundedUtil.drawRound(x, y, width, height, radius, color);
    }

    private static void outline(GuiGraphics g, float x, float y, float width, float height, float radius,
                                float thickness, Color color) {
        g.flush();
        RoundedUtil.drawRoundOutline(x, y, width, height, radius, thickness, new Color(0, 0, 0, 0), color);
    }

    private static String formatName(Category cat) {
        String n = cat.name();
        return n.substring(0, 1).toUpperCase() + n.substring(1).toLowerCase();
    }

    public static class Theme {
        public final String name;
        public Color c1, c2;

        public Theme(String name, Color c1, Color c2) {
            this.name = name;
            this.c1 = c1;
            this.c2 = c2;
        }

        public Color[] getRotated(float angle) {
            return getOrbit(spin());
        }

        public Color[] getOrbit(float angle) {
            float p = angle / 360f;
            Color topLeft = cyclic(p);
            Color topRight = cyclic(p - 0.25f);
            Color bottomRight = cyclic(p - 0.5f);
            Color bottomLeft = cyclic(p - 0.75f);
            return new Color[]{bottomLeft, topLeft, bottomRight, topRight};
        }

        private Color cyclic(float t) {
            float wave = 0.5f - 0.5f * (float) Math.cos(t * Math.PI * 2.0);
            return ColorUtil.interpolateColorC(c1, c2, wave);
        }

        public Color getAccent() {
            return c1;
        }
    }

    public ClickGui() {
        super(Component.empty());
        this.currentCategory = Category.values()[0];

        for (Category cat : Category.values()) {
            categoryButtons.add(new CategoryButton(cat));
        }

        updateModules();
    }

    private float panelX() {
        return (this.width - guiWidth) / 2f;
    }

    private float panelY() {
        return (this.height - guiHeight) / 2f;
    }

    private float windowX() {
        return panelX() + 110f;
    }

    private float windowY() {
        return panelY() + 35f;
    }

    private float windowW() {
        return 233f;
    }

    private float windowH() {
        return 158f;
    }

    private float contentX() {
        return windowX() + 4f;
    }

    private float contentY() {
        return windowY() + 4f;
    }

    private float contentW() {
        return windowW() - 8f;
    }

    private float contentH() {
        return windowH() - 8f;
    }

    private float columnW() {
        return (contentW() - COL_GAP) / 2f;
    }

    private boolean showThemes() {
        return currentCategory == Category.THEME && query.trim().isEmpty();
    }

    private float searchEase() {
        return searchAnim * searchAnim * (3f - 2f * searchAnim);
    }

    private float[] searchRect() {
        float e = searchEase();
        float sx = panelX() + 240f + (120f - 240f) * e;
        float sw = 87f + (207f - 87f) * e;
        return new float[]{sx, panelY() + 7.5f, sw, 20f};
    }

    private float[] categoryRect(int index) {
        int n = categoryButtons.size();
        float gap = 0f;
        float top = panelY() + 62f;
        float avail = guiHeight - 62f - 46f;
        float h = Math.min(20f, (avail - gap * (n - 1)) / n);
        h = Math.max(20f, h);
        return new float[]{panelX() + 10f, top + index * (h + gap), 90f, h};
    }

    private float[] themeRect(int index) {
        float gap = 6f;
        float w = (contentW() - gap * 2f) / 3f;
        float h = 26f;
        int col = index % 3;
        int row = index / 3;
        return new float[]{contentX() + col * (w + gap), contentY() + row * (h + gap), w, h};
    }

    private float editorX(int color) {
        return contentX() + color * (columnW() + COL_GAP);
    }

    private float[] sliderRect(int color, int channel) {
        return new float[]{editorX(color) + 11f, contentY() + 112f + channel * 13f, columnW() - 36f, 4f};
    }

    private void updateCustomColor(int mouseX) {
        if (dragColor < 0 || dragChannel < 0) return;
        float[] r = sliderRect(dragColor, dragChannel);
        float pct = Math.max(0f, Math.min(1f, (mouseX - r[0]) / r[2]));
        Theme custom = THEMES[CUSTOM_INDEX];
        Color current = dragColor == 0 ? custom.c1 : custom.c2;
        int[] rgb = {current.getRed(), current.getGreen(), current.getBlue()};
        rgb[dragChannel] = Math.round(pct * 255f);
        Color updated = new Color(rgb[0], rgb[1], rgb[2]);
        if (dragColor == 0) custom.c1 = updated;
        else custom.c2 = updated;
    }

    private void updateModules() {
        moduleComponents.clear();
        scrollOffset = 0f;
        scrollTarget = 0f;
        String q = query.trim().toLowerCase();
        for (Module mod : b.instance.manager.modules) {
            boolean match = q.isEmpty() ? mod.category == currentCategory : mod.name.toLowerCase().contains(q);
            if (match) {
                moduleComponents.add(new ModuleComponent(mod));
            }
        }
        layoutModules();
    }

    private void layoutModules() {
        float[] colH = {0f, 0f};
        for (ModuleComponent comp : moduleComponents) {
            int col = colH[0] <= colH[1] ? 0 : 1;
            comp.col = col;
            comp.relativeY = colH[col];
            colH[col] += comp.getTotalHeight();
        }
        contentHeight = Math.max(colH[0], colH[1]);
        scrollTarget = Math.max(0f, Math.min(scrollTarget, getMaxScroll()));
    }

    private float getMaxScroll() {
        return Math.max(0f, contentHeight - contentH());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (showThemes()) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);

        if (MathUtil.isHover((int) mouseX, (int) mouseY, contentX(), contentY(), contentW(), contentH())) {
            scrollTarget -= (float) scrollY * SCROLL_SPEED;
            scrollTarget = Math.max(0f, Math.min(scrollTarget, getMaxScroll()));
            return true;
        }

        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(guiGraphics, mouseX, mouseY, partialTicks);

        float x = panelX();
        float y = panelY();

        float searchTarget = (searchFocused || !query.isEmpty()) ? 1f : 0f;
        searchAnim += (searchTarget - searchAnim) * 0.2f;
        if (Math.abs(searchTarget - searchAnim) < 0.003f) searchAnim = searchTarget;
        float e = searchEase();

        float orbitAngle = spin();
        Color[] bg = getCurrentTheme().getOrbit(orbitAngle);
        Color[] bg2 = getCurrentTheme().getOrbit(orbitAngle);

        for (int i = 0; i < bg.length; i++) {
            bg[i] = alpha(bg[i], THEME_ALPHA);
            bg2[i] = alpha(bg2[i], 255);
        }

        BlurUtil.drawRoundedBlur(guiGraphics, x, y, guiWidth, guiHeight, 30, 10, Color.WHITE);
        RefractionUtil.drawRounded(guiGraphics, x, y, guiWidth, guiHeight, 30f,
                new RefractionUtil.Settings()
                    .refraction(5f)
                    .edgeWidth(25f)
                    .dispersion(0.0f)
                    .blur(0.0f)
                    .highlight(0.5f)
                    .alpha(1f)
                    .tint(new Color(255, 255, 255, 10)));

        gradient(guiGraphics, x, y, guiWidth, guiHeight, 30f, bg[0], bg[1], bg[2], bg[3]);
        StencilUtil.initStencilToWrite();
        gradient(guiGraphics, x + 0.5f, y + 0.5f, guiWidth - 1, guiHeight - 1, 29, bg[0], bg[1], bg[2], bg[3]);
        StencilUtil.readStencilBuffer(0);
        GlowUtil.drawGlowGradient2(guiGraphics, x, y, guiWidth, guiHeight, 15, bg2[0], bg2[1], bg2[2], bg2[3]);
        StencilUtil.uninitStencilBuffer();

        guiGraphics.flush();
        RoundedUtil.drawRoundOutlineGradient(x - 1, y - 1, guiWidth + 2, guiHeight + 2, 30f, 0.5f, bg2[0], bg2[1], bg2[2], bg2[3]);

        StencilUtil.initStencilToWrite();
        rect(guiGraphics, x + 5, y + 5, 100, guiHeight - 10, 6, new Color(255, 255, 255, 60));
        StencilUtil.readStencilBuffer(1);
        gradient(guiGraphics, x + 5, y + 5, 150, guiHeight - 10, 25, new Color(0, 0, 0, 70), new Color(0, 0, 0, 50), new Color(0, 0, 0, 50), new Color(0, 0, 0, 50));
        StencilUtil.uninitStencilBuffer();

        StencilUtil.initStencilToWrite();
        rect(guiGraphics, x + 110, y + 5, guiWidth - 110, 25, 5, new Color(255, 255, 255, 60));
        StencilUtil.readStencilBuffer(1);
        gradient(guiGraphics, x + 85, y + 5, guiWidth - 90, guiHeight, 25, new Color(0, 0, 0, 70), new Color(0, 0, 0, 50), new Color(0, 0, 0, 50), new Color(0, 0, 0, 50));
        StencilUtil.uninitStencilBuffer();

        float[] sr = searchRect();
        StencilUtil.initStencilToWrite();
        rect(guiGraphics, sr[0], sr[1], sr[2], sr[3], 10, new Color(255, 255, 255, 100));
        StencilUtil.readStencilBuffer(1);
        gradient(guiGraphics, sr[0], sr[1], sr[2], sr[3], 0, new Color(0, 0, 0, 70), new Color(0, 0, 0, 50), new Color(0, 0, 0, 50), new Color(0, 0, 0, 50));
        StencilUtil.uninitStencilBuffer();
        outline(guiGraphics, sr[0], sr[1], sr[2], sr[3], 10, 1f, new Color(255, 255, 255, (int) (40 + 110 * e)));

        StencilUtil.initStencilToWrite();
        rect(guiGraphics, windowX(), windowY(), windowW(), windowH(), WINDOW_R, new Color(255, 255, 255, 60));
        StencilUtil.readStencilBuffer(1);
        gradient(guiGraphics, windowX(), windowY(), windowW(), windowH(), WINDOW_R, new Color(0, 0, 0, 70), new Color(0, 0, 0, 50), new Color(0, 0, 0, 50), new Color(0, 0, 0, 50));
        StencilUtil.uninitStencilBuffer();

        StencilUtil.initStencilToWrite();
        rect(guiGraphics, x + 15, y + guiHeight - 33.5f, 87, 22, 10, new Color(255, 255, 255, 60));
        rect(guiGraphics, x + 25, y + guiHeight - 42, 107, 22, 10, new Color(255, 255, 255, 60));
        StencilUtil.readStencilBuffer(1);
        gradient(guiGraphics, x + 15, y + guiHeight - 33.5f, 87, 22, 0, new Color(0, 0, 0, 70), new Color(0, 0, 0, 50), new Color(0, 0, 0, 50), new Color(0, 0, 0, 50));
        StencilUtil.uninitStencilBuffer();
        RenderUtil.dh(guiGraphics, mc.player, x + 20, y + 169.5f, 16, 16, 6, Color.WHITE);
        outline(guiGraphics, x + 19, y + 168.5f, 18, 18, 8, 1.5f, Color.WHITE);
        rect(guiGraphics, x + 28, y + 178.5f, 8, 8, 3, Color.GREEN);

        StencilUtil.initStencilToWrite();
        rect(guiGraphics, x + 18, y + 16, 25 - 2, 25 - 2, 8, Color.WHITE);
        StencilUtil.readStencilBuffer(0);
        GlowUtil.drawGlowRound(guiGraphics, x + 17, y + 15, 25, 25, 10, 10, Color.WHITE.getRGB());
        StencilUtil.uninitStencilBuffer();
        outline(guiGraphics, x + 17, y + 15, 25, 25, 10, 3, Color.WHITE);
        rect(guiGraphics, x + 18, y + 16, 77, 25 - 2, 9, new Color(255, 255, 255, 50));
        b.fontManager.COMFORTAA_BOLD[2].drawGlowString(guiGraphics, "S", x + 19, y + 13, new Color(255, 255, 255, 255).getRGB(), new Color(255, 255, 255, 255).getRGB(), 7, 30f);
        b.fontManager.COMFORTAA_BOLD[2].drawGlowString(guiGraphics, "Singularity", x + 45, y + 20, new Color(255, 255, 255, 255).getRGB(), new Color(255, 255, 255, 255).getRGB(), 5, 7f);
        b.fontManager.COMFORTAA_BOLD[2].drawGlowString(guiGraphics, "version 0.1", x + 46, y + 28, new Color(255, 255, 255, 255).getRGB(), new Color(255, 255, 255, 255).getRGB(), 5, 6f);

        b.fontManager.COMFORTAA_BOLD[2].drawGlowString(guiGraphics, "Categories:", x + 22, y + 50, new Color(255, 255, 255, 255).getRGB(), new Color(255, 255, 255, 255).getRGB(), 5, 6f);

        LivingEntity entityToRender = mc.player;
        if (entityToRender == null) return;

        String name = entityToRender.getName().getString();
        if (name.length() > 7) {
            name = name.substring(0, 7) + "..";
        }
        b.fontManager.COMFORTAA_BOLD[2].drawString(guiGraphics, name, x + 39, y + 170, -1, 8f);
        b.fontManager.COMFORTAA_BOLD[2].drawString(guiGraphics, "online", x + 39, y + 178, new Color(255, 255, 255, 150).getRGB(), 6f);

        RenderUtil.drawImage(guiGraphics, ResourceLocation.fromNamespaceAndPath("minecraft", "betelgeise/icons/lupa.png"), sr[0] + 3f, sr[1] + 2.5f, 17, 17);
        if (query.isEmpty()) {
            b.fontManager.COMFORTAA_BOLD[2].drawString(guiGraphics, "Search", sr[0] + 19f, y + 13, new Color(255, 255, 255, searchFocused ? 150 : 255).getRGB(), 8f);
            if (searchFocused && (System.currentTimeMillis() / 500L) % 2L == 0L) {
                rect(guiGraphics, sr[0] + 19f, sr[1] + 5f, 1f, 10f, 0.5f, Color.WHITE);
            }
        } else {
            b.fontManager.SFUI[0].drawString(guiGraphics, query, sr[0] + 20f, y + 13.5f, Color.WHITE.getRGB());
            if (searchFocused && (System.currentTimeMillis() / 500L) % 2L == 0L) {
                float qw = b.fontManager.SFUI[0].getStringWidth(query);
                rect(guiGraphics, sr[0] + 21f + qw, sr[1] + 5f, 1f, 10f, 0.5f, Color.WHITE);
            }
        }

        Theme theme = getCurrentTheme();

        for (int i = 0; i < categoryButtons.size(); i++) {
            CategoryButton btn = categoryButtons.get(i);
            float[] r = categoryRect(i);
            boolean hovered = MathUtil.isHover(mouseX, mouseY, r[0], r[1], r[2], r[3]);
            boolean active = currentCategory == btn.category;
            btn.render(guiGraphics, r[0], r[1], r[2], r[3], hovered, active, theme, orbitAngle);
        }

        float titleAlpha = 1f - e;
        if (titleAlpha > 0.02f) {
            String title = formatName(currentCategory);
            b.fontManager.COMFORTAA_BOLD[2].drawString(guiGraphics, "Category: " + title, x + 118 - 14f * e, y + 12,
                new Color(255, 255, 255, (int) (255 * titleAlpha)).getRGB(), 11f);
        }

        if (showThemes()) {
            renderThemeButtons(guiGraphics, mouseX, mouseY);
            if (currentThemeIndex == CUSTOM_INDEX) {
                renderCustomEditor(guiGraphics);
            }
        } else {
            scrollOffset += (scrollTarget - scrollOffset) * 0.25f;
            if (Math.abs(scrollTarget - scrollOffset) < 0.05f) scrollOffset = scrollTarget;

            float cx = contentX();
            float cy = contentY();
            float cw = contentW();
            float ch = contentH();
            float colW = columnW();

            guiGraphics.flush();
            StencilUtil.initStencilToWrite();
            rect(guiGraphics, cx, cy, cw, ch, WINDOW_R - 4f, new Color(255, 255, 255, 60));
            StencilUtil.readStencilBuffer(1);

            if (moduleComponents.isEmpty()) {
                String empty = "No modules";
                float ew = b.fontManager.SFUI[0].getStringWidth(empty);
                b.fontManager.SFUI[0].drawString(guiGraphics, empty, cx + cw / 2f - ew / 2f, cy + ch / 2f - 4f, new Color(255, 255, 255, 140).getRGB());
            }
            ModuleComponent.clipTop = cy;
            ModuleComponent.clipBottom = cy + ch;
            for (ModuleComponent mod : moduleComponents) {
                float mx0 = cx + mod.col * (colW + COL_GAP);
                float my0 = cy + mod.relativeY - scrollOffset;
                if (my0 + mod.getTotalHeight() < windowY() || my0 > windowY() + windowH()) continue;
                mod.render(guiGraphics, mx0, my0, colW, mouseX, mouseY);
            }

            float maxScroll = getMaxScroll();
            if (maxScroll > 0f) {
                float trackH = ch;
                float thumbH = Math.max(20f, trackH * (ch / contentHeight));
                float thumbY = (scrollOffset / maxScroll) * (trackH - thumbH);
                float trackX = cx + cw + 1f;
                rect(guiGraphics, trackX, cy, 2f, trackH, 1f, new Color(255, 255, 255, 30));
                rect(guiGraphics, trackX, cy + thumbY, 2f, thumbH, 1f, new Color(255, 255, 255, 160));
            }

            StencilUtil.uninitStencilBuffer();
        }

        super.render(guiGraphics, mouseX, mouseY, partialTicks);
    }

    private void renderThemeButtons(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        for (int i = 0; i < THEMES.length; i++) {
            Theme theme = THEMES[i];
            float[] r = themeRect(i);
            float bx = r[0], by = r[1], btnW = r[2], btnH = r[3];

            Color[] rotated = theme.getOrbit(spin());

            boolean hovered = MathUtil.isHover(mouseX, mouseY, bx, by, btnW, btnH);
            boolean active = currentThemeIndex == i;

            if (active) {
                rect(guiGraphics, bx - 1.5f, by - 1.5f, btnW + 3f, btnH + 3f, 8f,
                    Color.WHITE);
            }

            gradient(guiGraphics, bx, by, btnW, btnH, 7f,
                rotated[0], rotated[1], rotated[2], rotated[3]);

            if (hovered && !active) {
                rect(guiGraphics, bx, by, btnW, btnH, 7f,
                    new Color(255, 255, 255, 30));
            }

            float nameWidth = b.fontManager.SFUI[0].getStringWidth(theme.name);
            rect(guiGraphics, bx + btnW / 2f - nameWidth / 2f - 4f, by + btnH / 2f - 7f,
                nameWidth + 8f, 14f, 5f, new Color(0, 0, 0, 120));
            b.fontManager.SFUI[0].drawString(guiGraphics, theme.name,
                bx + btnW / 2f - nameWidth / 2f, by + btnH / 2f - 4f, Color.WHITE.getRGB());
        }
    }

    private void renderCustomEditor(GuiGraphics guiGraphics) {
        Theme custom = THEMES[CUSTOM_INDEX];
        String[] labels = {"R", "G", "B"};
        Color[] channelColors = {new Color(255, 0, 0), new Color(0, 255, 0), new Color(0, 0, 255)};

        for (int c = 0; c < 2; c++) {
            Color color = c == 0 ? custom.c1 : custom.c2;
            int[] rgb = {color.getRed(), color.getGreen(), color.getBlue()};
            float ex = editorX(c);

            b.fontManager.SFUI[0].drawString(guiGraphics, "Color " + (c + 1), ex, contentY() + 97f, Color.WHITE.getRGB());
            rect(guiGraphics, ex + columnW() - 24f, contentY() + 96f, 20f, 10f, 4f, color);
            outline(guiGraphics, ex + columnW() - 24f, contentY() + 96f, 20f, 10f, 4f, 1f, Color.WHITE);

            for (int i = 0; i < 3; i++) {
                float[] r = sliderRect(c, i);
                float pct = rgb[i] / 255f;
                b.fontManager.SFUI[0].drawString(guiGraphics, labels[i], ex, r[1] - 2f, Color.WHITE.getRGB());
                rect(guiGraphics, r[0], r[1], r[2], r[3], 2f, new Color(0, 0, 0, 120));
                if (pct > 0f) {
                    rect(guiGraphics, r[0], r[1], r[2] * pct, r[3], 2f, channelColors[i]);
                }
                rect(guiGraphics, r[0] + r[2] * pct - 3.5f, r[1] - 1.5f, 7f, 7f, 3.5f, Color.WHITE);
                b.fontManager.SFUI[0].drawString(guiGraphics, String.valueOf(rgb[i]), r[0] + r[2] + 6f, r[1] - 2f, Color.WHITE.getRGB());
            }
        }
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {}

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int mx = (int) mouseX;
        int my = (int) mouseY;

        float[] sr = searchRect();
        if (button == 0 && MathUtil.isHover(mx, my, sr[0], sr[1], sr[2], sr[3])) {
            searchFocused = true;
            return true;
        }
        searchFocused = false;

        for (int i = 0; i < categoryButtons.size(); i++) {
            CategoryButton btn = categoryButtons.get(i);
            float[] r = categoryRect(i);
            if (button == 0 && MathUtil.isHover(mx, my, r[0], r[1], r[2], r[3])) {
                boolean hadQuery = !query.isEmpty();
                if (hadQuery) query = "";
                if (currentCategory != btn.category || hadQuery) {
                    currentCategory = btn.category;
                    updateModules();
                }
                return true;
            }
        }

        if (showThemes()) {
            for (int i = 0; i < THEMES.length; i++) {
                float[] r = themeRect(i);
                if (button == 0 && MathUtil.isHover(mx, my, r[0], r[1], r[2], r[3])) {
                    currentThemeIndex = i;
                    return true;
                }
            }
            if (button == 0 && currentThemeIndex == CUSTOM_INDEX) {
                for (int c = 0; c < 2; c++) {
                    for (int i = 0; i < 3; i++) {
                        float[] r = sliderRect(c, i);
                        if (MathUtil.isHover(mx, my, r[0] - 4f, r[1] - 4f, r[2] + 8f, 12f)) {
                            dragColor = c;
                            dragChannel = i;
                            updateCustomColor(mx);
                            return true;
                        }
                    }
                }
            }
        } else {
            if (MathUtil.isHover(mx, my, contentX(), contentY(), contentW(), contentH())) {
                float cx = contentX();
                float cy = contentY();
                float colW = columnW();
                for (ModuleComponent mod : moduleComponents) {
                    float mx0 = cx + mod.col * (colW + COL_GAP);
                    float my0 = cy + mod.relativeY - scrollOffset;
                    if (mod.click(mx, my, button, mx0, my0, colW)) {
                        layoutModules();
                        return true;
                    }
                }
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        updateCustomColor((int) mouseX);
        for (ModuleComponent mod : moduleComponents) {
            mod.drag((int) mouseX);
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragColor = -1;
        dragChannel = -1;
        for (ModuleComponent mod : moduleComponents) {
            mod.releaseSlider();
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (searchFocused) {
            if (codePoint >= 32 && codePoint != 127 && query.length() < MAX_QUERY) {
                query += codePoint;
                updateModules();
            }
            return true;
        }
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (searchFocused) {
            if (keyCode == 256 || keyCode == 257 || keyCode == 335) {
                searchFocused = false;
            } else if (keyCode == 259) {
                if (!query.isEmpty()) {
                    query = query.substring(0, query.length() - 1);
                    updateModules();
                }
            }
            return true;
        }

        boolean consumed = false;
        for (ModuleComponent mod : moduleComponents) {
            if (mod.key(keyCode)) consumed = true;
        }
        if (consumed) return true;
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static class CategoryButton {
        public final Category category;
        private float hoverAnim = 0f;
        private float activeAnim = 0f;

        public CategoryButton(Category category) {
            this.category = category;
        }

        public void render(GuiGraphics g, float rx, float ry, float rw, float rh, boolean hovered, boolean active, Theme theme, float angle) {
            hoverAnim += ((hovered ? 1f : 0f) - hoverAnim) * 0.25f;
            activeAnim += ((active ? 1f : 0f) - activeAnim) * 0.25f;

            if (activeAnim > 0.02f) {
                Color[] rot = theme.getOrbit(angle);
                int glowA = (int) (255 * activeAnim);
                GlowUtil.drawGlowRound(g, rx, ry, rw / 2f, rh, 6, 8, alpha(rot[0], glowA).getRGB());
                GlowUtil.drawGlowRound(g, rx + rw / 2f, ry, rw / 2f, rh, 6, 8, alpha(rot[2], glowA).getRGB());

                gradient(g, rx, ry, rw, rh, 6,
                    alpha(rot[0], (int) (255 * activeAnim)),
                    alpha(rot[1], (int) (255 * activeAnim)),
                    alpha(rot[2], (int) (255 * activeAnim)),
                    alpha(rot[3], (int) (255 * activeAnim)));
                outline(g, rx, ry, rw, rh, 6, 1f, new Color(255, 255, 255, (int) (180 * activeAnim)));
            }

            float dotSize = 4f;
            rect(g, rx + 8f, ry + rh / 2f - dotSize / 2f, dotSize, dotSize, 2f,
                new Color(255, 255, 255, (int) (110 + 145 * Math.max(activeAnim, hoverAnim))));

            int textAlpha = (int) (170 + 85 * Math.max(activeAnim, hoverAnim));
            b.fontManager.COMFORTAA_BOLD[2].drawString(g, formatName(category), rx + 18f + 2f * hoverAnim, ry + rh / 2f - 4.5f,
                new Color(255, 255, 255, textAlpha).getRGB(), 8f);
        }
    }

    private static class ModuleComponent {
        public final Module module;
        public float relativeY;
        public int col;
        private boolean binding = false;
        private boolean expanded = false;
        private NumberSetting draggingSlider = null;
        private float sliderX = 0f;
        private float sliderW = 1f;
        private float hoverAnim = 0f;
        private float enableAnim = 0f;

        private static float clipTop = 0f;
        private static float clipBottom = 0f;

        private static final float MODULE_H = 24f;
        private static final float SETTING_H = 22f;

        public ModuleComponent(Module module) {
            this.module = module;
        }

        private void text(GuiGraphics g, String s, float x, float y, int color) {
            if (y < clipTop || y + 8f > clipBottom) return;
            b.fontManager.SFUI[0].drawString(g, s, x, y, color);
        }

        private boolean hasSettings() {
            return module.settings != null && !module.settings.isEmpty();
        }

        public float getTotalHeight() {
            float h = MODULE_H + 4f;
            if (!expanded || !hasSettings()) return h;
            h += 3f;
            for (Setting s : module.settings) {
                if (s.shouldBeShownTenacityClickgui()) continue;
                h += s instanceof MultipleBoolSetting mbs
                    ? SETTING_H + mbs.getBoolSettings().size() * SETTING_H
                    : SETTING_H;
            }
            h += 3f;
            return h;
        }

        private String fit(String text, float maxW) {
            if (b.fontManager.SFUI[0].getStringWidth(text) <= maxW) return text;
            String t = text;
            while (t.length() > 1 && b.fontManager.SFUI[0].getStringWidth(t + "..") > maxW) {
                t = t.substring(0, t.length() - 1);
            }
            return t + "..";
        }

        public void render(GuiGraphics guiGraphics, float rx, float ry, float rw, int mouseX, int mouseY) {
            Theme theme = ClickGui.getCurrentTheme();
            Color accent = theme.getAccent();

            boolean hovered = MathUtil.isHover(mouseX, mouseY, rx, ry, rw, MODULE_H);
            hoverAnim += ((hovered ? 1f : 0f) - hoverAnim) * 0.25f;
            enableAnim += ((module.enable ? 1f : 0f) - enableAnim) * 0.2f;

            boolean hasSettings = hasSettings();

            if (expanded && hasSettings) {
                float totalH = getTotalHeight() - 4f;
                rect(guiGraphics, rx, ry, rw, totalH, 8, new Color(255, 255, 255, 22));
            }

            rect(guiGraphics, rx, ry, rw, MODULE_H, 8, new Color(255, 255, 255, (int) (34 + 22 * hoverAnim)));

            if (enableAnim > 0.02f) {
                Color[] rot = theme.getOrbit(spin());
                int a = (int) (255 * enableAnim);
                gradient(guiGraphics, rx, ry, rw, MODULE_H, 8,
                    alpha(rot[0], a), alpha(rot[1], a), alpha(rot[2], a), alpha(rot[3], a));
            }

            outline(guiGraphics, rx, ry, rw, MODULE_H, 8, 1f,
                new Color(255, 255, 255, (int) (35 + 140 * enableAnim)));

            float rightPad = 6f;
            float arrowW = 0f;
            if (hasSettings) {
                String arrow = expanded ? "^" : "v";
                arrowW = b.fontManager.SFUI[0].getStringWidth(arrow);
                text(guiGraphics, arrow, rx + rw - arrowW - rightPad, ry + MODULE_H / 2f - 4f,
                    new Color(255, 255, 255, 200).getRGB());
                rightPad += arrowW + 5f;
            }

            float keyBadgeW = 0f;
            if (binding || module.key != 0) {
                String keyText = binding ? "..." : KeyUtil.getKey(module.key).toUpperCase();
                float keyWidth = b.fontManager.SFUI[0].getStringWidth(keyText);
                keyBadgeW = keyWidth + 8f;
                float kx = rx + rw - rightPad - keyBadgeW;
                rect(guiGraphics, kx, ry + MODULE_H / 2f - 7f, keyBadgeW, 14f, 5,
                    binding ? new Color(255, 255, 255, 90) : new Color(0, 0, 0, 55));
                text(guiGraphics, keyText, kx + 4f, ry + MODULE_H / 2f - 4f,
                    new Color(255, 255, 255, binding ? 255 : 200).getRGB());
                keyBadgeW += 4f;
            }

            float nameMax = rw - 12f - rightPad - keyBadgeW;
            int nameAlpha = (int) (200 + 55 * Math.max(enableAnim, hoverAnim));
            text(guiGraphics, fit(module.name, nameMax), rx + 8f, ry + MODULE_H / 2f - 4f,
                new Color(255, 255, 255, nameAlpha).getRGB());

            if (expanded && hasSettings) {
                float sy = ry + MODULE_H + 3f;
                for (Setting s : module.settings) {
                    if (s.shouldBeShownTenacityClickgui()) continue;
                    sy = renderSetting(guiGraphics, s, rx + 6f, sy, rw - 12f, mouseX, mouseY, accent, theme);
                }
            }
        }

        private void drawToggle(GuiGraphics g, float tx, float ty, boolean on, Color accent) {
            rect(g, tx, ty, 20f, 10f, 5f,
                on ? accent : new Color(0, 0, 0, 60));
            rect(g, on ? tx + 10.5f : tx + 1f, ty + 1f, 8.5f, 8f, 4f,
                on ? Color.WHITE : new Color(255, 255, 255, 150));
        }

        private float renderSetting(GuiGraphics g, Setting s, float sx, float sy, float sw, int mx, int my, Color accent, Theme theme) {
            int labelColor = new Color(255, 255, 255, 215).getRGB();

            if (s instanceof BooleanSetting bs) {
                boolean on = bs.isEnabled();
                if (MathUtil.isHover(mx, my, sx, sy, sw, SETTING_H))
                    rect(g, sx, sy, sw, SETTING_H, 5, new Color(255, 255, 255, 14));
                text(g, bs.name, sx + 5, sy + SETTING_H / 2f - 4f, labelColor);
                drawToggle(g, sx + sw - 25f, sy + SETTING_H / 2f - 5f, on, accent);
                return sy + SETTING_H;

            } else if (s instanceof NumberSetting ns) {
                text(g, ns.name, sx + 5, sy + 3, labelColor);
                String val = formatDouble(ns.getValue());
                float vw = b.fontManager.SFUI[0].getStringWidth(val);
                text(g, val, sx + sw - vw - 5, sy + 3, Color.WHITE.getRGB());
                float ty = sy + SETTING_H - 7f;
                float tw = sw - 10f;
                rect(g, sx + 5, ty, tw, 3f, 1.5f, new Color(0, 0, 0, 60));
                float pct = (float) ((ns.getValue() - ns.getMinValue()) / (ns.getMaxValue() - ns.getMinValue()));
                pct = Math.max(0f, Math.min(1f, pct));
                if (pct > 0f) {
                    Color[] rot = theme.getOrbit(spin());
                    gradient(g, sx + 5, ty, tw * pct, 3f, 1.5f, rot[0], rot[1], rot[2], rot[3]);
                }
                rect(g, sx + 5 + tw * pct - 3.5f, ty - 2f, 7f, 7f, 3.5f, Color.WHITE);
                return sy + SETTING_H;

            } else if (s instanceof ModeSetting ms) {
                if (MathUtil.isHover(mx, my, sx, sy, sw, SETTING_H))
                    rect(g, sx, sy, sw, SETTING_H, 5, new Color(255, 255, 255, 14));
                text(g, ms.name, sx + 5, sy + SETTING_H / 2f - 4f, labelColor);
                String mode = ms.getMode();
                float mw = b.fontManager.SFUI[0].getStringWidth(mode);
                rect(g, sx + sw - mw - 13, sy + SETTING_H / 2f - 7f, mw + 8, 14, 5, new Color(0, 0, 0, 55));
                text(g, mode, sx + sw - mw - 9, sy + SETTING_H / 2f - 4f, Color.WHITE.getRGB());
                return sy + SETTING_H;

            } else if (s instanceof MultipleBoolSetting mbs) {
                text(g, mbs.name, sx + 5, sy + SETTING_H / 2f - 4f, new Color(255, 255, 255, 150).getRGB());
                float subY = sy + SETTING_H;
                for (BooleanSetting sub : mbs.getBoolSettings()) {
                    boolean on = sub.isEnabled();
                    if (MathUtil.isHover(mx, my, sx + 6, subY, sw - 6, SETTING_H))
                        rect(g, sx + 6, subY, sw - 6, SETTING_H, 5, new Color(255, 255, 255, 14));
                    text(g, sub.name, sx + 11, subY + SETTING_H / 2f - 4f, labelColor);
                    drawToggle(g, sx + sw - 25f, subY + SETTING_H / 2f - 5f, on, accent);
                    subY += SETTING_H;
                }
                return subY;
            }

            return sy + SETTING_H;
        }

        private String formatDouble(double v) {
            if (v == Math.floor(v)) return String.valueOf((int) v);
            return String.format("%.2f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
        }

        public boolean click(int mouseX, int mouseY, int button, float rx, float ry, float rw) {
            boolean hasSettings = hasSettings();

            if (MathUtil.isHover(mouseX, mouseY, rx, ry, rw, MODULE_H)) {
                if (button == 0) {
                    if (hasSettings && mouseX > rx + rw - 18) {
                        expanded = !expanded;
                        return true;
                    }
                    module.toggle();
                    return true;
                } else if (button == 1) {
                    if (hasSettings) {
                        expanded = !expanded;
                        return true;
                    }
                } else if (button == 2) {
                    binding = !binding;
                    return true;
                }
            }

            if (expanded && hasSettings) {
                float sy = ry + MODULE_H + 3f;
                for (Setting s : module.settings) {
                    if (s.shouldBeShownTenacityClickgui()) continue;
                    float sx = rx + 6f, sw = rw - 12f;

                    if (s instanceof BooleanSetting bs) {
                        if (button == 0 && MathUtil.isHover(mouseX, mouseY, sx, sy, sw, SETTING_H)) {
                            bs.toggle();
                            return true;
                        }
                    } else if (s instanceof NumberSetting ns) {
                        float ty = sy + SETTING_H - 7f, tw = sw - 10f;
                        if (button == 0 && MathUtil.isHover(mouseX, mouseY, sx + 5, ty - 5, tw, 12)) {
                            float pct = Math.max(0f, Math.min(1f, (mouseX - (sx + 5)) / tw));
                            ns.setValue(ns.getMinValue() + pct * (ns.getMaxValue() - ns.getMinValue()));
                            draggingSlider = ns;
                            sliderX = sx + 5;
                            sliderW = tw;
                            return true;
                        }
                    } else if (s instanceof ModeSetting ms) {
                        if (MathUtil.isHover(mouseX, mouseY, sx, sy, sw, SETTING_H)) {
                            if (button == 0) ms.cycleForwards();
                            else if (button == 1) ms.cycleBackwards();
                            return true;
                        }
                    } else if (s instanceof MultipleBoolSetting mbs) {
                        float subY = sy + SETTING_H;
                        for (BooleanSetting sub : mbs.getBoolSettings()) {
                            if (button == 0 && MathUtil.isHover(mouseX, mouseY, sx + 6, subY, sw - 6, SETTING_H)) {
                                sub.toggle();
                                return true;
                            }
                            subY += SETTING_H;
                        }
                    }

                    sy += s instanceof MultipleBoolSetting mbs2
                        ? SETTING_H + mbs2.getBoolSettings().size() * SETTING_H
                        : SETTING_H;
                }
            }

            return false;
        }

        public void drag(int mouseX) {
            if (draggingSlider == null) return;
            float pct = Math.max(0f, Math.min(1f, (mouseX - sliderX) / sliderW));
            draggingSlider.setValue(draggingSlider.getMinValue() + pct * (draggingSlider.getMaxValue() - draggingSlider.getMinValue()));
        }

        public void releaseSlider() {
            draggingSlider = null;
        }

        public boolean key(int key) {
            if (binding) {
                module.key = (key == 256) ? 0 : key;
                binding = false;
                return true;
            }
            return false;
        }
    }
}