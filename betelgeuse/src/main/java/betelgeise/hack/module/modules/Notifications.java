package betelgeise.hack.module.modules;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import com.google.common.eventbus.Subscribe;
import betelgeise.hack.b;
import betelgeise.hack.clickGui.ClickGui;
import betelgeise.hack.event.EventRender2D;
import betelgeise.hack.module.Category;
import betelgeise.hack.module.Module;
import betelgeise.hack.utils.RenderUtil;
import betelgeise.hack.utils.StencilUtil;
import betelgeise.hack.utils.BlurUtil;
import betelgeise.hack.utils.GlowUtil;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

public class Notifications extends Module {

    public static final List<Notification> notifications = new ArrayList<>();

    private static final ResourceLocation ICON = ResourceLocation.fromNamespaceAndPath("minecraft", "betelgeise/image/bh.png");

    public Notifications() {
        super("Notifications", Category.VISUAL);
    }

    public static void notify(String moduleName, boolean state) {
        notifications.add(new Notification(moduleName, state));
    }

    @Subscribe
    public void onRender2D(EventRender2D e) {
        GuiGraphics guiGraphics = e.getGuiGraphics();
        float speed = 16.0f;
        float angle = (System.currentTimeMillis() % (int)(360 * speed)) / speed;
        Color[] colors = ClickGui.getCurrentTheme().getRotated(angle);
        PostProcessing p = (PostProcessing) b.instance.manager.getModule(PostProcessing.class);

        long current = System.currentTimeMillis();
        notifications.removeIf(n -> current - n.startTime > 2300);

        int screenWidth = mc.getWindow().getGuiScaledWidth();
        float startY = 10;

        for (Notification n : notifications) {
            long age = current - n.startTime;
            float scale = 1.0f;

            if (age < 150) {
                scale = age / 150.0f;
            } else if (age > 2000) {
                scale = 1.0f - ((age - 2000) / 300.0f);
            }
            scale = Math.max(0.001f, Math.min(1.0f, scale));

            String text = n.moduleName + " " + (n.state ? "Enabled" : "Disabled");
            int textWidth = (int) b.fontManager.COMFORTAA_BOLD[2].getStringWidth(text, 14f);
            float width = textWidth + 5;
            float height = 30;

            float x = (screenWidth - (width + 55)) / 2.0f;
            float y = startY;

            guiGraphics.pose().pushPose();
            float centerX = x + (width + 55) / 2.0f;
            float centerY = y + height / 2.0f;
            guiGraphics.pose().translate(centerX, centerY, 0);
            guiGraphics.pose().scale(scale, scale, 1.0f);
            guiGraphics.pose().translate(-centerX, -centerY, 0);
            if (p.Blur.isEnabled() && scale >= 1.0f) {
                BlurUtil.drawBlur(x + 11, y, width + 45, height, p.br.getValue().floatValue());
            }
            if (p.Glow.isEnabled()) {
                StencilUtil.initStencilToWrite();
                RenderUtil.drawRoundedRect(guiGraphics, x + 11.5f, y + 0.5f, width + 44, height - 1, 9, new Color(0, 0, 40, 180));
                StencilUtil.readStencilBuffer(0);
                GlowUtil.drawGlowGradient2(guiGraphics, x + 16, y, width + 35, height, p.gr.getValue().intValue(), colors[0], colors[1], colors[2], colors[3]);
                StencilUtil.uninitStencilBuffer();
            }
            StencilUtil.initStencilToWrite();
            RenderUtil.drawRoundedRect(guiGraphics, x + 11.5f, y + 0.5f, width + 44, height - 1, 9, new Color(0, 0, 40, 180));
            StencilUtil.readStencilBuffer(0);
            RenderUtil.drawRoundedGradientRect(guiGraphics, x + 6, y, width + 55, height, 13.5f, colors[0], colors[1], colors[2], colors[3]);
            StencilUtil.uninitStencilBuffer();

            Color stateColorTransparent1 = n.state ? new Color(0, 255, 0, 150) : new Color(255, 0, 0, 150);
            Color stateColorTransparent2 = n.state ? new Color(0, 255, 0, 50) : new Color(255, 0, 0, 50);
            RenderUtil.drawRoundedRect(guiGraphics, x + 11, y, width + 45, height, 9, new Color(0, 0, 40, 100));

            b.fontManager.COMFORTAA_BOLD[2].drawString(guiGraphics, n.moduleName + " ", 40 + x, 8.25f + y, -1, 14f);
            float moduleNameWidth = b.fontManager.COMFORTAA_BOLD[2].getStringWidth(n.moduleName + " ", 14f);
            int statusColor = n.state ? new Color(0, 255, 0).getRGB() : new Color(255, 0, 0).getRGB();
            b.fontManager.COMFORTAA_BOLD[2].drawString(guiGraphics, n.state ? "Enabled" : "Disabled", 40 + x + moduleNameWidth + 10, 8.25f + y, statusColor, 14f);

            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(17.5f + x + 10, 5 + y + 10, 0);
            guiGraphics.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees((System.currentTimeMillis() % 3600L) / 2.0f));
            RenderUtil.drawImage(guiGraphics, ICON, -10, -10, 20, 20, stateColorTransparent1);
            guiGraphics.pose().popPose();

            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(17.5f + x + 10, 5 + y + 10, 0);
            guiGraphics.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees((System.currentTimeMillis() % 3600L) / 1.0f));
            RenderUtil.drawImage(guiGraphics, ICON, -10, -10, 20, 20, stateColorTransparent1);
            guiGraphics.pose().popPose();

            RenderUtil.drawRoundedRect(guiGraphics, x + 22.75f, y + 11, 10, 10, 5, new Color(0, 0, 0));
            RenderUtil.drawRoundedRect(guiGraphics, x + 22.75f, y + 11, 10, 10, 2.5f, stateColorTransparent2);

            guiGraphics.pose().popPose();

            startY += (height + 5) * scale;
        }
    }

    public static class Notification {
        public String moduleName;
        public boolean state;
        public long startTime;

        public Notification(String moduleName, boolean state) {
            this.moduleName = moduleName;
            this.state = state;
            this.startTime = System.currentTimeMillis();
        }
    }
}