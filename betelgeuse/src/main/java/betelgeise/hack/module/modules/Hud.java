package betelgeise.hack.module.modules;

import com.google.common.eventbus.Subscribe;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import betelgeise.hack.b;
import betelgeise.hack.clickGui.ClickGui;
import betelgeise.hack.event.EventRender2D;
import betelgeise.hack.module.Category;
import betelgeise.hack.module.Module;
import betelgeise.hack.settings.impl.BooleanSetting;
import betelgeise.hack.utils.BlurUtil;
import betelgeise.hack.utils.DragUtil;
import betelgeise.hack.utils.GlowUtil;
import betelgeise.hack.utils.KeyUtil;
import betelgeise.hack.utils.RefractionUtil;
import betelgeise.hack.utils.RoundedUtil;
import betelgeise.hack.utils.StencilUtil;
import betelgeise.hack.utils.animations.Direction;
import betelgeise.hack.utils.animations.impl.DecelerateAnimation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.CoreShaders;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Hud extends Module {

    private final Minecraft mc = Minecraft.getInstance();

    private final BooleanSetting showPotions = new BooleanSetting("Potions", true);
    private final BooleanSetting showKeybinds = new BooleanSetting("Keybinds", true);
    private final BooleanSetting showStats = new BooleanSetting("Statistics", true);
    private final BooleanSetting showInventory = new BooleanSetting("Inventory", true);
    private final BooleanSetting showArmor = new BooleanSetting("ArmorHUD", true);
    private final BooleanSetting showWatermark = new BooleanSetting("Watermark", true);

    private final DragUtil potionDrag = new DragUtil(400, 15, 80, 20);
    private final DragUtil keybindDrag = new DragUtil(300, 15, 80, 20);
    private final DragUtil statDrag = new DragUtil(400, 130, 160, 58);
    private final DragUtil invDrag = new DragUtil(400, 230, 160, 58);
    private final DragUtil armorDrag = new DragUtil(400, 310, 142, 82);
    private final DragUtil watermarkDrag = new DragUtil(5, 5, 150, 20);

    private final DecelerateAnimation potionScaleAnim = new DecelerateAnimation(300, 1.0);
    private final DecelerateAnimation keybindScaleAnim = new DecelerateAnimation(300, 1.0);
    private final DecelerateAnimation invScaleAnim = new DecelerateAnimation(300, 1.0);
    private final DecelerateAnimation armorScaleAnim = new DecelerateAnimation(300, 1.0);
    private final Map<Module, Row> keybindRows = new HashMap<>();
    private final Map<Holder<MobEffect>, Row> potionRows = new LinkedHashMap<>();

    private float panelCenterX = 0f;
    private float panelCenterY = 0f;
    private float panelScale = 1f;

    public static long startTime = System.currentTimeMillis();
    public static int kills = 0;
    public static int deaths = 0;

    private static class Row {
        private String name;
        private String value;
        private final DecelerateAnimation anim = new DecelerateAnimation(250, 1.0);
    }

    public Hud() {
        super("Hud", Category.VISUAL);
        addSettings(showPotions, showKeybinds, showStats, showInventory, showArmor, showWatermark);
    }

    @Subscribe
    public void onRender2D(EventRender2D e) {
        if (mc.player == null || mc.level == null) return;
        GuiGraphics gui = e.getGuiGraphics();

        if (showPotions.isEnabled()) renderPotions(gui);
        if (showKeybinds.isEnabled()) renderKeybinds(gui);
        if (showStats.isEnabled()) renderStatBoard(gui);
        if (showInventory.isEnabled()) renderInventory(gui);
        if (showArmor.isEnabled()) renderArmorHud(gui);
        if (showWatermark.isEnabled()) renderWatermark(gui);
    }

    private void beginScale(GuiGraphics gui, float x, float y, float w, float h, float scale) {
        panelCenterX = x + w / 2f;
        panelCenterY = y + h / 2f;
        panelScale = scale;
        gui.flush();
        gui.pose().pushPose();
        gui.pose().translate(panelCenterX, panelCenterY, 0);
        gui.pose().scale(scale, scale, 1);
        gui.pose().translate(-panelCenterX, -panelCenterY, 0);
    }

    private void endScale(GuiGraphics gui) {
        gui.flush();
        gui.pose().popPose();
        panelScale = 1f;
    }

    private float sx(float x) {
        return panelCenterX + (x - panelCenterX) * panelScale;
    }

    private float sy(float y) {
        return panelCenterY + (y - panelCenterY) * panelScale;
    }

    private float ss(float value) {
        return value * panelScale;
    }

    private void scaledRound(float x, float y, float w, float h, float radius, Color color) {
        RoundedUtil.drawRound(sx(x), sy(y), ss(w), ss(h), ss(radius), color);
    }

    private void scaledGradientRound(float x, float y, float w, float h, float radius, Color c1, Color c2, Color c3, Color c4) {
        RoundedUtil.drawGradientRound(sx(x), sy(y), ss(w), ss(h), ss(radius), c1, c2, c3, c4);
    }

    private void scaledRoundOutlineGradient(float x, float y, float w, float h, float radius, float thickness, Color c1, Color c2, Color c3, Color c4) {
        RoundedUtil.drawRoundOutlineGradient(sx(x), sy(y), ss(w), ss(h), ss(radius), ss(thickness), c1, c2, c3, c4);
    }

    private void scaledBlur(GuiGraphics gui, float x, float y, float w, float h) {
        BlurUtil.drawRoundedBlur(gui, sx(x), sy(y), ss(w), ss(h), Math.round(ss(8)), 2, Color.WHITE);
    }

    private void scaledRefraction(GuiGraphics gui, float x, float y, float w, float h) {
        RefractionUtil.drawRounded(gui, sx(x), sy(y), ss(w), ss(h), Math.round(ss(8)),
                new RefractionUtil.Settings()
                    .refraction(100f)
                    .edgeWidth(ss(5f))
                    .dispersion(0.0f)
                    .blur(0.0f)
                    .highlight(0.0f)
                    .alpha(1f)
                    .tint(new Color(255, 255, 255, 0)));
    }

    private void renderPotions(GuiGraphics gui) {
        Map<Holder<MobEffect>, MobEffectInstance> effects = new LinkedHashMap<>();
        for (MobEffectInstance effect : mc.player.getActiveEffects()) {
            effects.put(effect.getEffect(), effect);
        }

        boolean open = updatePanel(potionScaleAnim, !effects.isEmpty(), !potionRows.isEmpty());

        for (Map.Entry<Holder<MobEffect>, MobEffectInstance> entry : effects.entrySet()) {
            Row row = potionRows.get(entry.getKey());
            if (row == null) {
                if (!open) continue;
                row = new Row();
                potionRows.put(entry.getKey(), row);
            }
            MobEffectInstance effect = entry.getValue();
            MutableComponent nameComp = effect.getEffect().value().getDisplayName().copy();
            if (effect.getAmplifier() >= 1 && effect.getAmplifier() <= 9) {
                nameComp.append(CommonComponents.SPACE).append(Component.translatable("enchantment.level." + (effect.getAmplifier() + 1)));
            }
            row.name = nameComp.getString();
            row.value = MobEffectUtil.formatDuration(effect, 1.0F, mc.level.tickRateManager().tickrate()).getString();
            row.anim.setDirection(Direction.FORWARDS);
        }

        for (Map.Entry<Holder<MobEffect>, Row> entry : potionRows.entrySet()) {
            if (!effects.containsKey(entry.getKey())) entry.getValue().anim.setDirection(Direction.BACKWARDS);
        }
        potionRows.entrySet().removeIf(en -> !effects.containsKey(en.getKey()) && en.getValue().anim.finished(Direction.BACKWARDS));

        renderPanel(gui, potionDrag, potionScaleAnim, new ArrayList<>(potionRows.values()), "Potions", "E", 5, 1, 13f);
    }

    private void renderKeybinds(GuiGraphics gui) {
        boolean hasBinds = false;
        for (Module m : b.instance.manager.modules) {
            if (m.enable && m.key != 0) {
                hasBinds = true;
                break;
            }
        }

        boolean open = updatePanel(keybindScaleAnim, hasBinds, !keybindRows.isEmpty());

        for (Module m : b.instance.manager.modules) {
            Row row = keybindRows.get(m);
            if (m.enable && m.key != 0) {
                if (row == null) {
                    if (!open) continue;
                    row = new Row();
                    keybindRows.put(m, row);
                }
                row.name = m.name;
                row.value = KeyUtil.getKey(m.key);
                row.anim.setDirection(Direction.FORWARDS);
            } else if (row != null) {
                row.anim.setDirection(Direction.BACKWARDS);
            }
        }
        keybindRows.entrySet().removeIf(en -> !(en.getKey().enable && en.getKey().key != 0) && en.getValue().anim.finished(Direction.BACKWARDS));

        List<Row> rows = new ArrayList<>();
        for (Module m : b.instance.manager.modules) {
            Row row = keybindRows.get(m);
            if (row != null) rows.add(row);
        }

        renderPanel(gui, keybindDrag, keybindScaleAnim, rows, "Hotkeys", "C", 4, 0, 15f);
    }

    private boolean updatePanel(DecelerateAnimation scaleAnim, boolean hasContent, boolean hasRows) {
        boolean visible = hasContent || hasRows || mc.screen instanceof ChatScreen;
        scaleAnim.setDirection(visible ? Direction.FORWARDS : Direction.BACKWARDS);
        return scaleAnim.finished(Direction.FORWARDS);
    }

    private void renderPanel(GuiGraphics gui, DragUtil drag, DecelerateAnimation scaleAnim, List<Row> rows, String title, String icon, float iconX, float iconY, float iconSize) {
        float scale = (float) scaleAnim.getOutput();
        if (scale < 0.01f) return;

        float x = drag.x;
        float y = drag.y;
        float w = 90;
        float h = 19;
        for (Row row : rows) {
            h += 12 * (float) row.anim.getOutput();
        }

        float angle = (System.currentTimeMillis() % 5760) / 16f;
        Color[] colors = ClickGui.getCurrentTheme().getRotated(angle);
        Color c1 = colors[0], c2 = colors[1], c3 = colors[2], c4 = colors[3];
        Color C1 = new Color(c1.getRed(), c1.getGreen(), c1.getBlue(), 120);
        Color C2 = new Color(c2.getRed(), c2.getGreen(), c2.getBlue(), 120);
        Color C3 = new Color(c3.getRed(), c3.getGreen(), c3.getBlue(), 120);
        Color C4 = new Color(c4.getRed(), c4.getGreen(), c4.getBlue(), 120);
        int white = Color.WHITE.getRGB();

        PostProcessing pp = (PostProcessing) b.instance.manager.getModule(PostProcessing.class);

        beginScale(gui, x, y, w, h, scale);

        scaledBlur(gui, x - 1, y - 1, w + 2, h + 2);
        StencilUtil.initStencilToWrite();
        scaledGradientRound(x, y, w, h, 8, Color.WHITE, Color.WHITE, Color.WHITE, Color.WHITE);
        StencilUtil.readStencilBuffer(0);
        GlowUtil.drawGlowGradient2Round(gui, x, y, w, h, pp.gr.getValue().intValue(), 8, c1, c2, c3, c4);
        gui.flush();
        StencilUtil.uninitStencilBuffer();
        scaledRefraction(gui, x - 1, y - 1, w + 2, h + 2);
        scaledGradientRound(x, y, w, h, 8, C1, C2, C3, C4);
        scaledRoundOutlineGradient(x - 1.5f, y - 1.5f, w + 3, h + 3, 9, 0.5f, c1, c2, c3, c4);
        gui.flush();

        StencilUtil.initStencilToWrite();
        scaledRound(x + 1, y + 1, w - 2, h - 2, 7, Color.WHITE);
        StencilUtil.readStencilBuffer(1);
        scaledRound(x + 1, y + 1, w - 2, 16, 2, new Color(0, 0, 0, 50));
        scaledRound(x + 1, y + 1, w - 2, h - 2, 2, new Color(0, 0, 0, 50));
        gui.flush();
        StencilUtil.uninitStencilBuffer();

        b.fontManager.BENZIN[2].drawGlowString(gui, title, x + 22, y + 2, white, white, 10, 9);
        b.fontManager.ICONS[2].drawGradientString(gui, icon, x + iconX, y + iconY, iconSize, c1, c2, c3, c4);

        float currentY = y + 20;
        for (Row row : rows) {
            float progress = (float) row.anim.getOutput();
            int alpha = Math.round(255 * Math.max(0f, Math.min(1f, (progress - 0.75f) * 4f)));

            if (alpha >= 5) {
                int color = new Color(255, 255, 255, alpha).getRGB();
                float vw = b.fontManager.COMFORTAA_BOLD[2].getStringWidth(row.value, 8f);
                float boxX = x + w - vw - 6.5f;
                float lineX = drawFadingName(gui, row.name, x + 5, currentY, alpha);
                float lineW = boxX - 3 - lineX;

                if (lineW > 0) {
                    gui.flush();
                    StencilUtil.initStencilToWrite();
                    scaledRound(lineX, currentY + 4.5f, lineW, 1, 0, Color.WHITE);
                    StencilUtil.readStencilBuffer(1);
                    GlowUtil.drawGlow(gui, lineX + 5, currentY - 5, lineW - 10, 50, 20, color);
                    gui.flush();
                    StencilUtil.uninitStencilBuffer();
                }

                scaledRound(boxX, currentY, vw + 3, 8, 3, new Color(10, 10, 10, 100 * alpha / 255));
                b.fontManager.COMFORTAA_BOLD[2].drawGlowString(gui, row.value, x + w - vw - 5, currentY, color, color, 7, 8f);
            }
            currentY += 12 * progress;
        }

        endScale(gui);
        drag.width = w;
        drag.height = h;
    }

    private float drawFadingName(GuiGraphics gui, String name, float x, float y, int opacity) {
        int white = new Color(255, 255, 255, opacity).getRGB();
        if (name.length() <= 8) {
            b.fontManager.COMFORTAA_BOLD[2].drawGlowString(gui, name, x, y, white, white, 7, 8f);
            return x + b.fontManager.COMFORTAA_BOLD[2].getStringWidth(name, 8f) + 3;
        }

        int fadeIndex = 8;
        while (fadeIndex > 0 && name.charAt(fadeIndex) == ' ') fadeIndex--;
        String solid = name.substring(0, fadeIndex);
        String letter = name.substring(fadeIndex, Math.min(name.length(), fadeIndex + 2));

        b.fontManager.COMFORTAA_BOLD[2].drawGlowString(gui, solid, x, y, white, white, 7, 8f);

        float start = x + b.fontManager.COMFORTAA_BOLD[2].getStringWidth(solid, 8f) + 1f;
        float width = b.fontManager.COMFORTAA_BOLD[2].getStringWidth(letter, 8f);
        int steps = 20;
        float step = width / steps;

        for (int i = 0; i < steps; i++) {
            float t = (i + 0.5f) / steps;
            int alpha = Math.max(5, Math.round(opacity * (1 - t * t * (3 - 2 * t))));
            gui.flush();
            StencilUtil.initStencilToWrite();
            scaledRound(start + i * step, y - 2, step, 14, 0, Color.WHITE);
            StencilUtil.readStencilBuffer(1);
            b.fontManager.COMFORTAA_BOLD[2].drawString(gui, letter, start, y, new Color(255, 255, 255, alpha).getRGB(), 8f);
            gui.flush();
            StencilUtil.uninitStencilBuffer();
        }
        return start + width;
    }

    private void drawStatText(GuiGraphics gui, String text, float x, float y, float size) {
        b.fontManager.COMFORTAA_BOLD[2].drawGlowString(gui, text, x, y, -1, new Color(255, 255, 255, 120).getRGB(), 4, size);
    }

    private float statWidth(String text, float size) {
        return b.fontManager.COMFORTAA_BOLD[2].getStringWidth(text, size);
    }

    private void drawArc(GuiGraphics gui, float cx, float cy, float inner, float outer, float start, float sweep, Color color) {
        if (sweep <= 0f) return;
        Color clear = new Color(color.getRed(), color.getGreen(), color.getBlue(), 0);
        float feather = 0.4f;

        gui.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(CoreShaders.POSITION_COLOR);

        drawArcStrip(gui, cx, cy, inner - feather, inner, start, sweep, clear, color);
        drawArcStrip(gui, cx, cy, inner, outer, start, sweep, color, color);
        drawArcStrip(gui, cx, cy, outer, outer + feather, start, sweep, color, clear);

        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private void drawArcStrip(GuiGraphics gui, float cx, float cy, float inner, float outer, float start, float sweep, Color innerColor, Color outerColor) {
        Matrix4f matrix = gui.pose().last().pose();
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        int steps = Math.max(2, (int) Math.ceil(90 * sweep));

        for (int i = 0; i <= steps; i++) {
            double angle = Math.PI * 2 * (start + sweep * i / steps) - Math.PI / 2;
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            builder.addVertex(matrix, cx + cos * inner, cy + sin * inner, 0).setColor(innerColor.getRGB());
            builder.addVertex(matrix, cx + cos * outer, cy + sin * outer, 0).setColor(outerColor.getRGB());
        }

        BufferUploader.drawWithShader(builder.buildOrThrow());
    }

    private void drawBar(float x, float y, float w, float fraction) {
        RoundedUtil.drawRound(x, y, w, 2, 1, new Color(0, 0, 0, 90));
        if (fraction > 0f) {
            RoundedUtil.drawRound(x, y, Math.max(2f, w * Math.min(1f, fraction)), 2, 1, Color.WHITE);
        }
    }

    private void drawStatCard(GuiGraphics gui, String label, int value, float fraction, float x, float y, float w) {
        RoundedUtil.drawRound(x, y, w, 21.5f, 5, new Color(0, 0, 0, 60));
        RoundedUtil.drawRound(x + 3, y + 3.5f, 1.5f, 11, 0.7f, Color.WHITE);

        String text = String.valueOf(value);
        drawStatText(gui, label, x + 8, y + 5, 7f);
        drawStatText(gui, text, x + w - statWidth(text, 9f) - 5, y + 4, 9f);
        gui.flush();

        drawBar(x + 4, y + 16.5f, w - 8, fraction);
    }

    private void renderStatBoard(GuiGraphics gui) {
        float x = statDrag.x;
        float y = statDrag.y;
        float w = 160;
        float h = 58;

        float angle = (System.currentTimeMillis() % 5760) / 16f;
        Color[] colors = ClickGui.getCurrentTheme().getRotated(angle);
        Color c1 = colors[0], c2 = colors[1], c3 = colors[2], c4 = colors[3];
        Color C1 = new Color(c1.getRed(), c1.getGreen(), c1.getBlue(), 120);
        Color C2 = new Color(c2.getRed(), c2.getGreen(), c2.getBlue(), 120);
        Color C3 = new Color(c3.getRed(), c3.getGreen(), c3.getBlue(), 120);
        Color C4 = new Color(c4.getRed(), c4.getGreen(), c4.getBlue(), 120);

        PostProcessing pp = (PostProcessing) b.instance.manager.getModule(PostProcessing.class);

        gui.flush();
        scaledBlur(gui, x - 1, y - 1, w + 2, h + 2);
        StencilUtil.initStencilToWrite();
        scaledGradientRound(x, y, w, h, 10, Color.WHITE, Color.WHITE, Color.WHITE, Color.WHITE);
        StencilUtil.readStencilBuffer(0);
        GlowUtil.drawGlowGradient2Round(gui, x, y, w, h, pp.gr.getValue().intValue(), 10, c1, c2, c3, c4);
        gui.flush();
        StencilUtil.uninitStencilBuffer();
        scaledRefraction(gui, x - 1, y - 1, w + 2, h + 2);
        scaledGradientRound(x, y, w, h, 10, C1, C2, C3, C4);
        scaledRoundOutlineGradient(x - 1.5f, y - 1.5f, w + 3, h + 3, 11, 0.5f, c1, c2, c3, c4);
        gui.flush();

        StencilUtil.initStencilToWrite();
        scaledRound(x + 1, y + 1, w - 2, h - 2, 9, Color.WHITE);
        StencilUtil.readStencilBuffer(1);
        scaledRound(x + 1, y + 1, w - 2, h - 2, 2, new Color(0, 0, 0, 50));
        gui.flush();
        StencilUtil.uninitStencilBuffer();

        long elapsed = System.currentTimeMillis() - startTime;
        float progress = (elapsed % 3600000L) / 3600000f;
        float ringX = x + 29;
        float ringY = y + 29;

        drawArc(gui, ringX, ringY, 20f, 23f, 0f, 1f, new Color(0, 0, 0, 90));
        drawArc(gui, ringX, ringY, 20f, 23f, 0f, progress, Color.WHITE);
        double dotAngle = Math.PI * 2 * progress - Math.PI / 2;
        float dotX = ringX + (float) Math.cos(dotAngle) * 21.5f;
        float dotY = ringY + (float) Math.sin(dotAngle) * 21.5f;
        RoundedUtil.drawRound(dotX - 2.5f, dotY - 2.5f, 5, 5, 2.5f, Color.WHITE);

        String time = String.format("%02d:%02d:%02d",
                elapsed / 3600000,
                (elapsed / 60000) % 60,
                (elapsed / 1000) % 60);
        float timeSize = Math.min(7f, 7f * 31f / statWidth(time, 7f));
        drawStatText(gui, time, ringX - statWidth(time, timeSize) / 2f, ringY - timeSize / 2f, timeSize);
        gui.flush();

        RoundedUtil.drawRound(x + 58, y + 8, 1, 42, 0.5f, Color.WHITE);

        int total = kills + deaths;
        float killShare = total == 0 ? 0f : (float) kills / total;
        float deathShare = total == 0 ? 0f : (float) deaths / total;
        float cardX = x + 65;
        float cardW = w - 71;

        drawStatCard(gui, "Kills", kills, killShare, cardX, y + 6, cardW);
        drawStatCard(gui, "Deaths", deaths, deathShare, cardX, y + 30.5f, cardW);

        statDrag.width = w;
        statDrag.height = h;
    }

    private void renderInventory(GuiGraphics gui) {
        float x = invDrag.x;
        float y = invDrag.y;
        boolean hasItems = false;
        for (int i = 9; i < 36; i++) {
            if (!mc.player.inventoryMenu.slots.get(i).getItem().isEmpty()) {
                hasItems = true;
                break;
            }
        }

        updatePanel(invScaleAnim, hasItems, false);
        float scale = (float) invScaleAnim.getOutput();
        if (scale < 0.01f) return;

        float size = 14f;
        float gap = 3f;
        float pad = 5f;
        float w = pad * 2 + size * 9 + gap * 8;
        float h = pad * 2 + size * 3 + gap * 2;

        float angle = (System.currentTimeMillis() % 5760) / 16f;
        Color[] colors = ClickGui.getCurrentTheme().getRotated(angle);
        Color c1 = colors[0], c2 = colors[1], c3 = colors[2], c4 = colors[3];
        Color C1 = new Color(c1.getRed(), c1.getGreen(), c1.getBlue(), 120);
        Color C2 = new Color(c2.getRed(), c2.getGreen(), c2.getBlue(), 120);
        Color C3 = new Color(c3.getRed(), c3.getGreen(), c3.getBlue(), 120);
        Color C4 = new Color(c4.getRed(), c4.getGreen(), c4.getBlue(), 120);

        PostProcessing pp = (PostProcessing) b.instance.manager.getModule(PostProcessing.class);

        beginScale(gui, x, y, w, h, scale);

        scaledBlur(gui, x - 1, y - 1, w + 2, h + 2);
        StencilUtil.initStencilToWrite();
        scaledGradientRound(x, y, w, h, 10, Color.WHITE, Color.WHITE, Color.WHITE, Color.WHITE);
        StencilUtil.readStencilBuffer(0);
        GlowUtil.drawGlowGradient2Round(gui, x, y, w, h, pp.gr.getValue().intValue(), 10, c1, c2, c3, c4);
        gui.flush();
        StencilUtil.uninitStencilBuffer();
        scaledRefraction(gui, x - 1, y - 1, w + 2, h + 2);
        scaledGradientRound(x, y, w, h, 10, C1, C2, C3, C4);
        scaledRoundOutlineGradient(x - 1.5f, y - 1.5f, w + 3, h + 3, 11, 0.5f, c1, c2, c3, c4);
        scaledRound(x + 1, y + 1, w - 2, h - 2, 9, new Color(0, 0, 0, 50));
        gui.flush();

        for (int i = 0; i < 27; i++) {
            ItemStack stack = mc.player.inventoryMenu.slots.get(i + 9).getItem();
            float slotX = x + pad + (i % 9) * (size + gap);
            float slotY = y + pad + (i / 9) * (size + gap);
            scaledRound(slotX, slotY, size, size, 4, new Color(0, 0, 0, stack.isEmpty() ? 45 : 90));
        }

        for (int i = 0; i < 27; i++) {
            ItemStack stack = mc.player.inventoryMenu.slots.get(i + 9).getItem();
            if (stack.isEmpty()) continue;
            float slotX = x + pad + (i % 9) * (size + gap);
            float slotY = y + pad + (i / 9) * (size + gap);
            gui.pose().pushPose();
            gui.pose().translate(slotX + 1, slotY + 1, 0);
            gui.pose().scale(0.75f, 0.75f, 1);
            gui.renderItem(stack, 0, 0);
            gui.renderItemDecorations(mc.font, stack, 0, 0);
            gui.pose().popPose();
        }
        endScale(gui);

        invDrag.width = w;
        invDrag.height = h;
    }

    private void renderPlayerModel(GuiGraphics gui, float cx, float cy, float yawDeg, float scale) {
        Quaternionf quat = new Quaternionf().rotateZ((float) Math.PI);
        Quaternionf quatX = new Quaternionf().rotateX(0);
        quat.mul(quatX);

        float bodyRot = mc.player.yBodyRot;
        float yRot = mc.player.getYRot();
        float xRot = mc.player.getXRot();
        float headRotO = mc.player.yHeadRotO;
        float headRot = mc.player.yHeadRot;

        mc.player.yBodyRot = 180.0F + yawDeg;
        mc.player.setYRot(180.0F + yawDeg);
        mc.player.setXRot(0);
        mc.player.yHeadRot = mc.player.getYRot();
        mc.player.yHeadRotO = mc.player.getYRot();

        float entityScale = mc.player.getScale();
        Vector3f translate = new Vector3f(0.0F, mc.player.getBbHeight() / 2.0F, 0.0F);
        float renderScale = scale / entityScale;

        InventoryScreen.renderEntityInInventory(gui, cx, cy, renderScale, translate, quat, quatX, mc.player);

        mc.player.yBodyRot = bodyRot;
        mc.player.setYRot(yRot);
        mc.player.setXRot(xRot);
        mc.player.yHeadRotO = headRotO;
        mc.player.yHeadRot = headRot;
    }

    private boolean hasAnyArmor() {
        for (ItemStack stack : mc.player.getInventory().armor) {
            if (stack != null && !stack.isEmpty()) return true;
        }
        return false;
    }

    private void renderArmorHud(GuiGraphics gui) {
        boolean hasArmor = hasAnyArmor();
        armorScaleAnim.setDirection(hasArmor ? Direction.FORWARDS : Direction.BACKWARDS);
        float scale = (float) armorScaleAnim.getOutput();
        if (scale < 0.01f) return;

        float x = armorDrag.x;
        float y = armorDrag.y;
        float w = 142;
        float h = 82;

        float angle = (System.currentTimeMillis() % 5760) / 16f;
        Color[] colors = ClickGui.getCurrentTheme().getRotated(angle);
        Color c1 = colors[0], c2 = colors[1], c3 = colors[2], c4 = colors[3];
        Color C1 = new Color(c1.getRed(), c1.getGreen(), c1.getBlue(), 120);
        Color C2 = new Color(c2.getRed(), c2.getGreen(), c2.getBlue(), 120);
        Color C3 = new Color(c3.getRed(), c3.getGreen(), c3.getBlue(), 120);
        Color C4 = new Color(c4.getRed(), c4.getGreen(), c4.getBlue(), 120);
        int white = Color.WHITE.getRGB();

        PostProcessing pp = (PostProcessing) b.instance.manager.getModule(PostProcessing.class);

        beginScale(gui, x, y, w, h, scale);

        scaledBlur(gui, x - 1, y - 1, w + 2, h + 2);
        StencilUtil.initStencilToWrite();
        scaledGradientRound(x, y, w, h, 10, Color.WHITE, Color.WHITE, Color.WHITE, Color.WHITE);
        StencilUtil.readStencilBuffer(0);
        GlowUtil.drawGlowGradient2Round(gui, x, y, w, h, pp.gr.getValue().intValue(), 10, c1, c2, c3, c4);
        gui.flush();
        StencilUtil.uninitStencilBuffer();
        scaledRefraction(gui, x - 1, y - 1, w + 2, h + 2);
        scaledGradientRound(x, y, w, h, 10, C1, C2, C3, C4);
        scaledRoundOutlineGradient(x - 1.5f, y - 1.5f, w + 3, h + 3, 11, 0.5f, c1, c2, c3, c4);
        gui.flush();

        StencilUtil.initStencilToWrite();
        scaledRound(x + 1, y + 1, w - 2, h - 2, 9, Color.WHITE);
        StencilUtil.readStencilBuffer(1);
        scaledRound(x + 1, y + 1, w - 2, h - 2, 2, new Color(0, 0, 0, 65));
        gui.flush();
        StencilUtil.uninitStencilBuffer();

        String title = "Armor Info";
        float titleWidth = b.fontManager.BENZIN[2].getStringWidth(title, 9f);
        b.fontManager.BENZIN[2].drawGlowString(gui, title, x + (w - titleWidth) / 2f, y + 4, white, white, 8, 9f);

        float modelCx = x + 27f;
        float modelCy = y + 14f + (h - 14f - 3f) / 2f;
        gui.enableScissor((int) sx(x + 2), (int) sy(y + 14), (int) sx(x + 52), (int) sy(y + h - 3));
        float yawDeg = (float) Math.sin(System.currentTimeMillis() * 0.0015) * 15f;
        renderPlayerModel(gui, modelCx, modelCy, yawDeg, 24.5f);
        gui.disableScissor();

        ItemStack[] armor = new ItemStack[]{
                mc.player.getInventory().armor.get(3),
                mc.player.getInventory().armor.get(2),
                mc.player.getInventory().armor.get(1),
                mc.player.getInventory().armor.get(0)
        };

        float rowX = x + 56f;
        float rowStartY = y + 18f;
        float rowSpacing = 15.5f;
        float slotSize = 11f;
        float barX = rowX + slotSize + 6f;
        float barW = 40f;
        float barH = 6;
        float textX = barX + barW + 3f;

        for (int i = 0; i < 4; i++) {
            ItemStack stack = armor[i];
            float ry = rowStartY + i * rowSpacing;
            Color rowColor = i % 2 == 0 ? c1 : c2;
            Color rowColor2 = i % 2 == 0 ? c3 : c4;

            boolean hasItem = stack != null && !stack.isEmpty();
            int current = 0;
            int max = 0;
            if (hasItem && stack.getMaxDamage() > 0) {
                max = stack.getMaxDamage();
                current = max - stack.getDamageValue();
            }

            scaledRound(rowX, ry, slotSize, slotSize, 2.5f, new Color(0, 0, 0, hasItem ? 95 : 70));

            if (hasItem) {
                gui.pose().pushPose();
                gui.pose().translate(rowX + 1.1f, ry + 1.1f, 0);
                gui.pose().scale(0.55f, 0.55f, 1f);
                gui.renderItem(stack, 0, 0);
                gui.pose().popPose();

                float barY = ry + (slotSize - barH) / 2f;
                scaledRound(barX, barY, barW, barH, barH / 2f, new Color(0, 0, 0, 150));

                if (max > 0) {
                    float pct = Math.max(0f, Math.min(1f, (float) current / (float) max));
                    float fillW = barW * pct;
                    if (fillW > 0.5f) {
                        scaledGradientRound(barX + 1, barY + 1, fillW - 2, barH - 2, barH / 2f - 1, rowColor, rowColor, rowColor2, rowColor2);
                    }
                }

                String durText = String.valueOf(current);
                b.fontManager.COMFORTAA_BOLD[2].drawGlowString(gui, durText, textX, ry + 1.5f, white, new Color(255, 255, 255, 110).getRGB(), 4, 7.5f);
            }
        }

        endScale(gui);

        armorDrag.width = w;
        armorDrag.height = h;
    }

    private void renderWatermark(GuiGraphics gui) {
        float x = watermarkDrag.x;
        float y = watermarkDrag.y;

        float angle = (System.currentTimeMillis() % 5760) / 16f;
        Color[] colors = ClickGui.getCurrentTheme().getRotated(angle);
        Color c1 = colors[0], c2 = colors[1], c3 = colors[2], c4 = colors[3];

        String text = "evermore | fps: " + mc.getFps();
        String icon = "B";

        float fontSize = 12f;
        float iconSize = 12f;

        float padLeft = 5f;
        float gap = 1f;
        float padRight = 8f;

        float iconW = b.fontManager.ICONS[2].getStringWidth(icon, iconSize);
        float textW = b.fontManager.COMFORTAA_BOLD[2].getStringWidth(text, fontSize);

        float contentW = padLeft + iconW + gap + textW + padRight;
        float w = Math.max(contentW, 40f);
        float h = 20f;
        watermarkDrag.width = w;
        watermarkDrag.height = h;

        float iconX = x + padLeft;
        float textX = iconX + iconW + gap;

        StencilUtil.initStencilToWrite();
        RoundedUtil.drawRound(x + 1f, y + 1f, w - 2f, h - 2f, 8f, Color.WHITE);
        StencilUtil.readStencilBuffer(0);
        GlowUtil.drawGlowGradient2Round(gui, x, y, w, h, 20, 8, c2, c2, c1, c1);
        StencilUtil.uninitStencilBuffer();

        BlurUtil.drawRoundedBlur(gui, x, y, w, h, 8, 9, Color.WHITE);
        RoundedUtil.drawRound(x + 2f, y + 1.5f, w - 4f, h - 2f, 8f, new Color(100, 100, 100, 25));
        RefractionUtil.drawRounded(gui, x, y, w, h, 9, new RefractionUtil.Settings()
                .refraction(100f)
                .edgeWidth(ss(5f))
                .dispersion(0.0f)
                .blur(0.0f)
                .highlight(0.6f)
                .alpha(1f)
                .tint(new Color(255, 255, 255, 0)));
        StencilUtil.initStencilToWrite();
        RoundedUtil.drawRound(x + 2f, y + 1.5f, w - 4f, h - 2f, 7f, Color.WHITE);
        StencilUtil.readStencilBuffer(1);
        RoundedUtil.drawGradientRound(x, y, w, 2f, 0f, c2, c2, c1, c1);
        StencilUtil.uninitStencilBuffer();
        StencilUtil.initStencilToWrite();
        b.fontManager.ICONS[2].drawString(gui, icon, iconX, y + 2.5f, Color.WHITE.getRGB(), iconSize);
        b.fontManager.COMFORTAA_BOLD[2].drawString(gui, text, textX, y + 4, Color.WHITE.getRGB(), fontSize);
        StencilUtil.readStencilBuffer(1);
        RoundedUtil.drawGradientRound(x, y, w, h, 0f, c2, c2, c1, c1);
        StencilUtil.uninitStencilBuffer();
    }
}