package betelgeise.hack.module.modules;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.common.eventbus.Subscribe;
import betelgeise.hack.b;
import betelgeise.hack.clickGui.ClickGui;
import betelgeise.hack.event.EventRender2D;
import betelgeise.hack.utils.BlurUtil;
import betelgeise.hack.utils.GlowUtil;
import betelgeise.hack.utils.IMinecraft;
import betelgeise.hack.utils.RefractionUtil;
import betelgeise.hack.utils.RenderUtil;
import betelgeise.hack.utils.StencilUtil;
import betelgeise.hack.utils.font.api.Font;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.GuiMessageTag;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.ChatVisiblity;

public class chat implements IMinecraft {

    private static final float GLASS_RADIUS = 8f;
    private static final long APPEAR_MS = 350L;
    private static final float LIFETIME_TICKS = 200f;
    private static final float DISAPPEAR_TICKS = 12f;
    private static final long SCROLL_VISIBLE_MS = 2000L;

    private final Map<GuiMessage.Line, long[]> spawnTimes = new IdentityHashMap<>();
    private float scrollAlpha = 0f;
    private long lastFrame = 0L;

    private static class Entry {
        GuiMessage.Line line;
        int slot;
        boolean pending;
        boolean fading;
        long key;
        float alpha = 1f;
        float xOff = 0f;
        float rectAlpha = 1f;
        float rectX = 0f;
    }

    public chat() {
        b.instance.eventBus.register(this);
    }

    @Subscribe
    public void onRender2D(EventRender2D e) {
        if (mc.gui == null || mc.gui.getChat() == null) return;
        ChatComponent chat = mc.gui.getChat();
        if (mc.options.chatVisibility().get() == ChatVisiblity.HIDDEN) return;

        boolean isFocused = chat.isChatFocused();
        var messages = chat.trimmedMessages;
        long now = System.currentTimeMillis();

        updateScrollAlpha(chat, isFocused, now);

        if (messages.isEmpty()) return;

        if (spawnTimes.size() > 400) {
            Set<GuiMessage.Line> present = Collections.newSetFromMap(new IdentityHashMap<>());
            present.addAll(messages);
            spawnTimes.keySet().removeIf(k -> !present.contains(k));
        }

        int linesPerPage = chat.getLinesPerPage();
        int currentTicks = mc.gui.getGuiTicks();
        int scrollPos = chat.getScrollPos();
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);

        double scale = chat.getScale();
        double chatLineSpacing = mc.options.chatLineSpacing().get();
        float lineHeight = (float) (9.0 * (chatLineSpacing + 1.0) * scale);

        int width = (int) Math.ceil(chat.getWidth() + 8 * scale);
        int screenHeight = mc.getWindow().getGuiScaledHeight();
        int bottom = screenHeight - 40;
        int x = 2;
        float offscreen = x + width + 10f;

        List<Entry> entries = new ArrayList<>();
        int slot = 0;
        int settledCount = 0;
        int firstSettled = -1;

        for (int i = 0; i + scrollPos < messages.size() && i < linesPerPage; i++) {
            GuiMessage.Line line = messages.get(i + scrollPos);
            if (line == null) continue;

            float ageF = (currentTicks - line.addedTime()) + partial;
            if (!isFocused && ageF >= LIFETIME_TICKS) continue;

            long[] stored = spawnTimes.get(line);
            if (stored == null) {
                stored = new long[]{(currentTicks - line.addedTime()) < 10 ? now : 0L};
                spawnTimes.put(line, stored);
            }
            long spawn = stored[0];
            float t = Math.min(1f, Math.max(0f, (now - spawn) / (float) APPEAR_MS));

            Entry en = new Entry();
            en.line = line;
            en.slot = slot;

            if (t < 1f) {
                float eased = easeOutCubic(t);
                en.pending = true;
                en.key = spawn;
                en.alpha = eased;
                en.xOff = -offscreen * (1f - eased);
                en.rectAlpha = eased;
                en.rectX = en.xOff;
            } else {
                float dp = 0f;
                if (!isFocused) {
                    dp = Math.min(1f, Math.max(0f, (ageF - (LIFETIME_TICKS - DISAPPEAR_TICKS)) / DISAPPEAR_TICKS));
                }
                if (dp > 0f) {
                    float er = easeOutCubic(1f - dp);
                    en.fading = true;
                    en.key = line.addedTime();
                    en.alpha = 1f - dp;
                    en.xOff = -offscreen * dp * dp;
                    en.rectAlpha = er;
                    en.rectX = -offscreen * (1f - er);
                } else {
                    settledCount++;
                    if (firstSettled < 0) firstSettled = slot;
                }
            }

            entries.add(en);
            slot++;
        }

        if (slot == 0) return;

        GuiGraphics graphics = e.getGuiGraphics();

        if (settledCount > 0) {
            float mainH = settledCount * lineHeight;
            float mainY = bottom - (firstSettled + settledCount) * lineHeight;
            drawGlass(graphics, x, mainY, width, mainH, 1f);
        }

        int idx = 0;
        while (idx < entries.size()) {
            Entry first = entries.get(idx);
            if (!first.pending && !first.fading) {
                idx++;
                continue;
            }
            int count = 1;
            int j = idx + 1;
            while (j < entries.size()
                    && entries.get(j).pending == first.pending
                    && entries.get(j).fading == first.fading
                    && entries.get(j).key == first.key) {
                count++;
                j++;
            }
            float segH = count * lineHeight;
            float segY = bottom - (first.slot + count) * lineHeight;
            drawGlass(graphics, x + first.rectX, segY, width, segH, first.rectAlpha);
            idx = j;
        }

        Font font = null;
        if (b.fontManager != null && b.fontManager.BENZIN != null && b.fontManager.BENZIN.length > 1) {
            font = b.fontManager.BENZIN[1];
        }

        for (Entry en : entries) {
            if (en.alpha <= 0.05f) continue;

            float lineY = bottom - 1 - (en.slot + 1) * lineHeight;

            GuiMessageTag tag = en.line.tag();
            if (tag != null) {
                int indicatorColor = tag.indicatorColor() | ((int) (en.alpha * 255.0f) << 24);
                int fx = (int) (x - 2 + en.xOff);
                graphics.fill(fx, (int) lineY, fx + 2, (int) (lineY + lineHeight), indicatorColor);
            }

            renderCustomText(graphics, font, en.line.content(), x + 4 + en.xOff, lineY, en.alpha);
        }

        if (scrollAlpha > 0.01f && messages.size() > linesPerPage) {
            float sa = scrollAlpha * scrollAlpha * (3f - 2f * scrollAlpha);
            float trackH = slot * lineHeight;
            int maxScroll = messages.size() - linesPerPage;
            float barH = Math.max(10f, trackH * linesPerPage / messages.size());
            float progress = Math.min(1f, Math.max(0f, scrollPos / (float) maxScroll));
            float barBottom = bottom - progress * (trackH - barH);
            float barTop = barBottom - barH;
            float barX = x + width + 3f;
            int barAlpha = (int) (170 * (mc.options.chatOpacity().get() * 0.9 + 0.1) * sa);
            barAlpha = Math.max(0, Math.min(255, barAlpha));

            RenderUtil.drawRoundedRect(graphics, barX, barTop, 3f, barH, 1.5f, new Color(255, 255, 255, barAlpha));
        }
    }

    private void updateScrollAlpha(ChatComponent chat, boolean isFocused, long now) {
        float dt = lastFrame == 0L ? 0f : Math.min(100L, now - lastFrame);
        lastFrame = now;
        boolean show = isFocused && now - chat.getLastScrollTime() < SCROLL_VISIBLE_MS;
        float step = dt / 250f;
        if (show) {
            scrollAlpha = Math.min(1f, scrollAlpha + step);
        } else {
            scrollAlpha = Math.max(0f, scrollAlpha - step);
        }
    }

    private static float easeOutCubic(float t) {
        float inv = 1f - t;
        return 1f - inv * inv * inv;
    }

    private void drawGlass(GuiGraphics graphics, float fx, float fy, float fw, float fh, float alpha) {
        alpha = Math.max(0f, Math.min(1f, alpha));
        if (alpha <= 0.01f || fh < 1f) return;

        int x = Math.round(fx);
        int y = Math.round(fy);
        int width = Math.round(fw);
        int height = Math.round(fh);
        int a255 = (int) (alpha * 255f);

        PostProcessing p = (PostProcessing) b.instance.manager.getModule(PostProcessing.class);
        if (p != null && p.Blur != null && p.Blur.isEnabled()) {
            BlurUtil.drawRoundedBlur(graphics, x, y, width, height, GLASS_RADIUS, p.br.getValue().floatValue(), new Color(255, 255, 255, a255));
        }

        RefractionUtil.drawRounded(graphics, x, y, width, height, GLASS_RADIUS,
                new RefractionUtil.Settings()
                        .refraction(100f)
                        .edgeWidth(40f)
                        .dispersion(0.0f)
                        .blur(0.0f)
                        .highlight(0.1f)
                        .alpha(alpha)
                        .tint(new Color(255, 255, 255, (int) (10 * alpha))));

        if (p != null && p.Glow != null && p.Glow.isEnabled()) {
            float speed = 16.0f;
            float angle = (System.currentTimeMillis() % (int) (360 * speed)) / speed;
            Color[] themeColors = ClickGui.getCurrentTheme().getRotated(angle);

            Color[] colors = new Color[4];
            for (int i = 0; i < 4; i++) {
                colors[i] = new Color(themeColors[i].getRed(), themeColors[i].getGreen(), themeColors[i].getBlue(), (int) (themeColors[i].getAlpha() * alpha));
            }
            StencilUtil.initStencilToWrite();
            RefractionUtil.drawRounded(graphics, x, y, width, height, GLASS_RADIUS,
                    new RefractionUtil.Settings()
                            .refraction(100f)
                            .edgeWidth(40f)
                            .dispersion(0.0f)
                            .blur(0.0f)
                            .highlight(0.0f)
                            .alpha(1f)
                            .tint(new Color(255, 255, 255, 10)));
            StencilUtil.readStencilBuffer(0);
            GlowUtil.drawWaveGlow(graphics, x, y, width, height, p.gr.getValue().intValue(), 3, 3, 1, colors[0], colors[1], colors[2]);
            StencilUtil.uninitStencilBuffer();
        }
    }

    private void renderCustomText(GuiGraphics graphics, Font font, FormattedCharSequence sequence, float startX, float y, float baseAlpha) {
        final float[] currentX = {startX};
        final boolean[] afterPrefix = {false};
        int alphaInt = (int) (baseAlpha * 255.0f) & 0xFF;
        sequence.accept((index, style, codePoint) -> {
            String text = new String(Character.toChars(codePoint));

            int rgb = 0xFFFFFF;
            if (!afterPrefix[0] && style.getColor() != null) {
                rgb = style.getColor().getValue();
            }

            if (text.equals(":") || text.equals(">")) {
                afterPrefix[0] = true;
            }
            int finalColor = (alphaInt << 24) | (rgb & 0xFFFFFF);
            boolean canRenderWithCustomFont = false;
            if (font != null) {
                float customWidth = font.getStringWidth(text);
                if (customWidth > 0 || text.equals(" ")) {
                    canRenderWithCustomFont = true;
                }
            }

            if (canRenderWithCustomFont) {
                font.drawString(graphics, text, currentX[0], y, finalColor, 7);
                currentX[0] += font.getStringWidth(text, 7);
            } else {
                graphics.drawString(mc.font, text, (int) currentX[0], (int) ((int) y + 2.5), finalColor, true);
                currentX[0] += mc.font.width(text);
            }

            return true;
        });
    }
}