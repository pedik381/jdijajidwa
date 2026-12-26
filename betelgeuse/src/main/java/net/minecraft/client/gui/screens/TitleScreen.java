package net.minecraft.client.gui.screens;

import com.mojang.authlib.minecraft.BanDetails;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import com.mojang.realmsclient.gui.screens.RealmsNotificationsScreen;
import betelgeise.hack.b;
import betelgeise.hack.utils.BlurUtil;
import betelgeise.hack.utils.GlowUtil;
import betelgeise.hack.utils.RenderUtil;
import betelgeise.hack.utils.StencilUtil;
import java.awt.Color;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.SharedConstants;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.LogoRenderer;
import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import org.lwjgl.opengl.GL11;
import org.slf4j.Logger;

@OnlyIn(Dist.CLIENT)
public class TitleScreen extends Screen {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Component TITLE = Component.translatable("narrator.screen.title");
    private static final int FRAME_COUNT = 288;
    private static final ResourceLocation[] BG_FRAMES = new ResourceLocation[FRAME_COUNT];

    static {
        for (int i = 0; i < FRAME_COUNT; i++) {
            BG_FRAMES[i] = ResourceLocation.fromNamespaceAndPath("minecraft", "betelgeise/bg/" + (i + 1) + ".png");
        }
    }

    protected static final ResourceLocation ICON_PLAYER = ResourceLocation.fromNamespaceAndPath("minecraft", "betelgeise/player.png");
    protected static final ResourceLocation ICON_MULTIPLAYER = ResourceLocation.fromNamespaceAndPath("minecraft", "betelgeise/multiplayer.png");
    protected static final ResourceLocation ICON_SETTINGS = ResourceLocation.fromNamespaceAndPath("minecraft", "betelgeise/settings.png");
    protected static final ResourceLocation ICON_EXIT = ResourceLocation.fromNamespaceAndPath("minecraft", "betelgeise/exit.png");

    public static final Color[] PALETTE = new Color[] {
        new Color(255, 20, 50),
        new Color(180, 40, 255),
        new Color(0, 190, 255),
        new Color(40, 240, 110)
    };  
    public static int selectedPaletteIndex = 1;
    private Color currentBgColor = PALETTE[selectedPaletteIndex];
    private long colorChangeTime = 0;
    private float selectorXAnimate = 0;
    private boolean selectorInitialized = false;
    @Nullable
    private SplashRenderer splash;
    @Nullable
    private RealmsNotificationsScreen realmsNotificationsScreen;
    private float panoramaFade = 1.0F;
    private boolean fading;
    private long fadeInStart;
    private final LogoRenderer logoRenderer;
    private final int btnWidth = 110;
    private final int btnHeight = 23;
    private final int spacing = 2;
    private float srHeight = 540.0f;
    private float srWidth = 960.0f;
    public static int BUTTON_COUNT = 4;
    public float totalHeight = (float) (BUTTON_COUNT * btnHeight + (BUTTON_COUNT - 1) * spacing + 25);
    public float HEIGHT = this.totalHeight / 2.0f;

    private Button singleplayer;
    private Button multiplayer;
    private CustomNameBox nameBox;
    private Button settings;
    private Button exit;

    public TitleScreen() {
        this(false);
    }

    public TitleScreen(boolean p_96733_) {
        this(p_96733_, null);
    }

    public TitleScreen(boolean p_265779_, @Nullable LogoRenderer p_265067_) {
        super(TITLE);
        this.fading = p_265779_;
        this.logoRenderer = Objects.requireNonNullElseGet(p_265067_, () -> new LogoRenderer(false));
    }

    private boolean realmsNotificationsEnabled() {
        return this.realmsNotificationsScreen != null;
    }

    @Override
    public void tick() {
        if (this.realmsNotificationsEnabled()) {
            this.realmsNotificationsScreen.tick();
        }
    }

    public static void registerTextures(TextureManager p_378459_) {
        p_378459_.registerForNextReload(LogoRenderer.MINECRAFT_LOGO);
        p_378459_.registerForNextReload(LogoRenderer.MINECRAFT_EDITION);
        for (ResourceLocation frame : BG_FRAMES) {
            p_378459_.registerForNextReload(frame);
        }
        p_378459_.registerForNextReload(ICON_PLAYER);
        p_378459_.registerForNextReload(ICON_SETTINGS);
        p_378459_.registerForNextReload(ICON_EXIT);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    protected void init() {
        if (this.splash == null) {
            this.splash = this.minecraft.getSplashManager().getSplash();
        }

        int settingsWidth = (int)(btnWidth * 0.72f);
        int exitWidth = btnWidth - settingsWidth - spacing;

        this.singleplayer = new CustomRoundedButton(0, 0, btnWidth, btnHeight, Component.translatable("menu.singleplayer"), ICON_PLAYER, false, b -> this.minecraft.setScreen(new SelectWorldScreen(this)));
        
        Component multiplayerDisabledReason = this.getMultiplayerDisabledReason();
        boolean canPlayMultiplayer = multiplayerDisabledReason == null;
        Tooltip tooltip = multiplayerDisabledReason != null ? Tooltip.create(multiplayerDisabledReason) : null;
        
        this.multiplayer = new CustomRoundedButton(0, 0, btnWidth, btnHeight, Component.translatable("menu.multiplayer"), ICON_MULTIPLAYER, true, b -> {
            Screen screen = this.minecraft.options.skipMultiplayerWarning ? new JoinMultiplayerScreen(this) : new SafetyScreen(this);
            this.minecraft.setScreen(screen);
        });
        this.multiplayer.active = canPlayMultiplayer;
        this.multiplayer.setTooltip(tooltip);

        this.nameBox = new CustomNameBox(0, 0, btnWidth, btnHeight, Component.literal("Change name"), ICON_PLAYER);
        this.nameBox.setHint(Component.literal("name"));
        this.nameBox.setValue(this.minecraft.getUser().getName());

        this.settings = new CustomRoundedButton(0, 0, settingsWidth, btnHeight, Component.translatable("menu.options"), ICON_SETTINGS, false, b -> this.minecraft.setScreen(new OptionsScreen(this, this.minecraft.options)));
        this.exit = new CustomRoundedButton(0, 0, exitWidth, btnHeight, Component.empty(), ICON_EXIT, false, b -> this.minecraft.stop());

        this.addRenderableWidget(this.singleplayer);
        this.addRenderableWidget(this.multiplayer);
        this.addRenderableWidget(this.nameBox);
        this.addRenderableWidget(this.settings);
        this.addRenderableWidget(this.exit);

        if (this.realmsNotificationsScreen == null) {
            this.realmsNotificationsScreen = new RealmsNotificationsScreen();
        }
        if (this.realmsNotificationsEnabled()) {
            this.realmsNotificationsScreen.init(this.minecraft, this.width, this.height);
        }
    }

    @Nullable
    private Component getMultiplayerDisabledReason() {
        if (this.minecraft.allowsMultiplayer()) return null;
        if (this.minecraft.isNameBanned()) return Component.translatable("title.multiplayer.disabled.banned.name");
        BanDetails bandetails = this.minecraft.multiplayerBan();
        if (bandetails != null) return bandetails.expires() != null ? Component.translatable("title.multiplayer.disabled.banned.temporary") : Component.translatable("title.multiplayer.disabled.banned.permanent");
        return Component.translatable("title.multiplayer.disabled");
    }

    public static Color[] getThemeRotatedColors(float speed, float alphaPC) {
        if (selectedPaletteIndex < 0 || selectedPaletteIndex >= PALETTE.length) {
            selectedPaletteIndex = 0;
        }
        Color base = PALETTE[selectedPaletteIndex];
        Color dark = new Color(12, 12, 18);
        
        double angle = (System.currentTimeMillis() * 0.001 * speed) % (Math.PI * 2);
        float sin = (float) Math.sin(angle);
        float cos = (float) Math.cos(angle);

        Color c1 = interpolateColor(base, dark, (sin + 1.0f) * 0.5f);
        Color c2 = interpolateColor(base, dark, (cos + 1.0f) * 0.5f);
        Color c3 = interpolateColor(base, dark, (-sin + 1.0f) * 0.5f);
        Color c4 = interpolateColor(base, dark, (-cos + 1.0f) * 0.5f);

        return new Color[] {
            new Color(c1.getRed(), c1.getGreen(), c1.getBlue(), (int)(255 * alphaPC)),
            new Color(c2.getRed(), c2.getGreen(), c2.getBlue(), (int)(255 * alphaPC)),
            new Color(c3.getRed(), c3.getGreen(), c3.getBlue(), (int)(255 * alphaPC)),
            new Color(c4.getRed(), c4.getGreen(), c4.getBlue(), (int)(255 * alphaPC))
        };
    }

    private static Color interpolateColor(Color c1, Color c2, float ratio) {
        ratio = Mth.clamp(ratio, 0.0f, 1.0f);
        int r = (int) (c1.getRed() + ratio * (c2.getRed() - c1.getRed()));
        int g = (int) (c1.getGreen() + ratio * (c2.getGreen() - c1.getGreen()));
        int b = (int) (c1.getBlue() + ratio * (c2.getBlue() - c1.getBlue()));
        return new Color(r, g, b);
    }

    private float animate(float current, float target, float speed) {
        float delta = (target - current) * Math.min(1.0f, speed * (Util.getMillis() - this.lastInitTime) / 1000.0f);
        if (Math.abs(delta) < 0.01f) return target;
        return current + delta;
    }
    
    private long lastInitTime = Util.getMillis();

    @Override
    public void render(GuiGraphics p_282860_, int p_281753_, int p_283539_, float p_282628_) {
        float f = 1.0F;
        if (this.fading) {
            float f1 = (float)(Util.getMillis() - this.fadeInStart) / 2000.0F;
            if (f1 > 1.0F) { this.fading = false; this.panoramaFade = 1.0F; } 
            else { f1 = Mth.clamp(f1, 0.0F, 1.0F); f = Mth.clampedMap(f1, 0.5F, 1.0F, 0.0F, 1.0F); this.panoramaFade = Mth.clampedMap(f1, 0.0F, 0.5F, 0.0F, 1.0F); }
            this.fadeWidgets(f);
        }

        this.renderPanorama(p_282860_, p_282628_);

        int scaledWidth = this.width;
        int scaledHeight = this.height;
        this.srHeight += (scaledHeight / 2.0f) - this.srHeight;
        this.srWidth = scaledWidth / 2.0f;

        int startX = (int) (this.srWidth - (btnWidth / 2.0f));
        int startY = (int) (this.srHeight - this.HEIGHT);
        int step = btnHeight + spacing;
        int padding = 6;
        float rectX = startX - padding;
        float rectY = startY - padding;
        float rectWidth = btnWidth + (padding * 2);
        float rectHeight = this.totalHeight + (padding * 2);

        BlurUtil.drawBlur(rectX - 12.75f, rectY - 7.75f, rectWidth + 24, rectHeight + 32.5f, 4);
        RenderUtil.drawRoundedRect(p_282860_, rectX - 12.75f, rectY - 7.75f, rectWidth + 24, rectHeight + 32.5f, 8, new Color(180, 180, 180, 50));
        StencilUtil.initStencilToWrite();
        RenderUtil.drawRoundedRect(p_282860_, rectX - 11.75f, rectY - 6.75f, rectWidth + 22, rectHeight + 30.5f, 8, new Color(50, 50, 50));
        StencilUtil.readStencilBuffer(0);
        RenderUtil.drawRoundedRect(p_282860_, rectX - 14, rectY - 9, rectWidth + 26.5f, rectHeight + 35, 10, new Color(0, 0, 0));
        StencilUtil.uninitStencilBuffer();
        
        b.fontManager.SFUI[2].drawString(p_282860_, "Theme", rectX + 44.5f, rectY + rectHeight + 5, -1, 9);
        RenderUtil.drawRoundedRect(p_282860_, rectX + 20, rectY + rectHeight - 19, 82, 20, 8, new Color(255, 255, 255, 20));
        
        float screenWidth = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        float screenHeight = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        float textWidth = b.fontManager.TAHOMA[2].getStringWidth("SINGULARITY", 24); 
        float x = (screenWidth - textWidth) / 2.0f - 4;
        float y = (screenHeight / 2.0f) - 120.0f;
        Color paletteThemeColor = PALETTE[selectedPaletteIndex];
        b.fontManager.TAHOMA[2].drawString(p_282860_, "SINGULARITY", x - 2, y - 2, new Color(0, 0, 0, 100).getRGB(), 24);
        b.fontManager.TAHOMA[2].drawString(p_282860_, "SINGULARITY", x - 2.5f, y - 2.5f, new Color(0, 0, 0, 100).getRGB(), 24);
        b.fontManager.TAHOMA[2].drawString(p_282860_, "SINGULARITY", x - 3, y - 3, new Color(0, 0, 0, 100).getRGB(), 24);
        b.fontManager.TAHOMA[2].drawString(p_282860_, "SINGULARITY", x - 1.5f, y - 1.5f, new Color(paletteThemeColor.getRed(), paletteThemeColor.getGreen(), paletteThemeColor.getBlue(), (int)(255 * 0.3f)).getRGB(), 24);
        b.fontManager.TAHOMA[2].drawString(p_282860_, "SINGULARITY", x - 1, y - 1, new Color(paletteThemeColor.getRed(), paletteThemeColor.getGreen(), paletteThemeColor.getBlue(), (int)(255 * 0.3f)).getRGB(), 24);
        b.fontManager.TAHOMA[2].drawString(p_282860_, "SINGULARITY", x - 0.5f, y - 0.5f, new Color(paletteThemeColor.getRed(), paletteThemeColor.getGreen(), paletteThemeColor.getBlue(), (int)(255 * 0.3f)).getRGB(), 24);
        b.fontManager.TAHOMA[2].drawString(p_282860_, "SINGULARITY", x, y, new Color(paletteThemeColor.getRed(), paletteThemeColor.getGreen(), paletteThemeColor.getBlue(), (int)(255 * 0.5f)).getRGB(), 24);
        
        this.singleplayer.setX(startX); this.singleplayer.setY(startY);
        this.multiplayer.setX(startX); this.multiplayer.setY(startY + step);
        this.nameBox.setX(startX); this.nameBox.setY(startY + (step * 2));
        this.settings.setX(startX); this.settings.setY(startY + (step * 3));
        this.exit.setX(startX + this.settings.getWidth() + spacing); this.exit.setY(startY + (step * 3));

        float circlesY = startY + (step * 4) + 20;
        float circleRadius = 4;
        float gap = 20.0f;
        float totalCircleWidth = (PALETTE.length - 1) * gap;
        float circlesStartX = this.srWidth - (totalCircleWidth / 2.0f);

        float targetSelectorX = circlesStartX + (selectedPaletteIndex * gap);
        if (!selectorInitialized) { selectorXAnimate = targetSelectorX; selectorInitialized = true; }
        selectorXAnimate = animate(selectorXAnimate, targetSelectorX, 15.0f);
        RenderUtil.drawRoundedRect(p_282860_, selectorXAnimate - circleRadius - 2.0f, circlesY - circleRadius - 2.0f, (circleRadius + 2.0f) * 2, (circleRadius + 2.0f) * 2, 5, new Color(255, 255, 255, (int)(180 * f)));

        for (int i = 0; i < PALETTE.length; i++) {
            float cx = circlesStartX + (i * gap);
            Color c = PALETTE[i];
            RenderUtil.drawRoundedRect(p_282860_, cx - circleRadius, circlesY - circleRadius, circleRadius * 2, circleRadius * 2, 3.5f, new Color(c.getRed(), c.getGreen(), c.getBlue(), (int)(255 * f)));
        }
        
        lastInitTime = Util.getMillis();

        int i = Mth.ceil(f * 255.0F) << 24;
        if ((i & -67108864) != 0) {
        	RenderSystem.setTextureMatrix(new org.joml.Matrix4f());
        	GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        	GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);

            super.render(p_282860_, p_281753_, p_283539_, p_282628_);
            if (this.realmsNotificationsEnabled() && f >= 1.0F) this.realmsNotificationsScreen.render(p_282860_, p_281753_, p_283539_, p_282628_);
        }
    }

    private void fadeWidgets(float p_335005_) {
        for (GuiEventListener guieventlistener : this.children()) {
            if (guieventlistener instanceof AbstractWidget abstractwidget) abstractwidget.setAlpha(p_335005_);
        }
    }

    @Override
    public void renderBackground(GuiGraphics p_301363_, int p_300303_, int p_299762_, float p_300311_) {}

    @Override
    protected void renderPanorama(GuiGraphics guiGraphics, float partialTick) {
        if (BG_FRAMES.length == 0) return;
        long currentTime = Util.getMillis();
        int currentFrameIndex = (int) ((currentTime / (1000.0 / 24.0)) % BG_FRAMES.length);
        currentFrameIndex = Math.max(0, Math.min(currentFrameIndex, BG_FRAMES.length - 1));

        ResourceLocation currentFrame = BG_FRAMES[currentFrameIndex];
        if (currentFrame != null) {
            if (selectedPaletteIndex < 0 || selectedPaletteIndex >= PALETTE.length) {
                selectedPaletteIndex = 0;
            }
            RenderUtil.drawImage(guiGraphics, currentFrame, 0, 0, this.width, this.height, PALETTE[selectedPaletteIndex]);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            float step = btnHeight + spacing;
            float circlesY = (float)srHeight - HEIGHT + (step * 4) + 20;
            float totalCircleWidth = (PALETTE.length - 1) * 20.0f;
            float circlesStartX = (float)srWidth - (totalCircleWidth / 2.0f);

            for (int i = 0; i < PALETTE.length; i++) {
                float cx = circlesStartX + (i * 20.0f);
                double dx = mouseX - cx;
                double dy = mouseY - circlesY;
                if ((dx * dx + dy * dy) <= 8 * 8) {
                    if (selectedPaletteIndex != i) {
                        colorChangeTime = Util.getMillis();
                        selectedPaletteIndex = i;
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button) ? true : this.realmsNotificationsEnabled() && this.realmsNotificationsScreen.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void removed() { if (this.realmsNotificationsScreen != null) this.realmsNotificationsScreen.removed(); }
    @Override
    public void added() { super.added(); if (this.realmsNotificationsScreen != null) this.realmsNotificationsScreen.added(); lastInitTime = Util.getMillis(); }

    private class CustomNameBox extends EditBox {
        private float hoverAlpha = 0;
        private long lastRenderTime = Util.getMillis();
        private final ResourceLocation icon;

        public CustomNameBox(int x, int y, int width, int height, Component title, ResourceLocation icon) {
            super(Minecraft.getInstance().font, x, y, width, height, title);
            this.icon = icon;
            this.setBordered(false); 
            this.setMaxLength(16);
            this.setResponder(this::onNameChanged);
        }

        private void onNameChanged(String newName) {
            String trimmed = newName.trim();
            if (!trimmed.isEmpty()) {
                Minecraft mc = Minecraft.getInstance();
                User oldUser = mc.getUser();
                User newUser = new User(
                    trimmed,
                    oldUser.getProfileId(),
                    oldUser.getAccessToken(),
                    oldUser.getXuid(),
                    oldUser.getClientId(),
                    oldUser.getType()
                );
                try {
                    java.lang.reflect.Field userField = Minecraft.class.getDeclaredField("user");
                    userField.setAccessible(true);
                    userField.set(mc, newUser);
                } catch (Exception e) {
                    try {
                        for (java.lang.reflect.Field field : Minecraft.class.getDeclaredFields()) {
                            if (field.getType() == User.class) {
                                field.setAccessible(true);
                                field.set(mc, newUser);
                                break;
                            }
                        }
                    } catch (Exception ex) {
                        ex.printStackTrace();
                    }
                }
            }
        }

        @Override
        public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
            long now = Util.getMillis();
            float delta = (now - lastRenderTime) / 1000.0f;
            lastRenderTime = now;

            float targetAlpha = (this.isHoveredOrFocused() || this.isFocused()) ? 1.0f : 0.0f;
            if (hoverAlpha != targetAlpha) {
                float speed = 4.0f; 
                hoverAlpha += (targetAlpha - hoverAlpha) * Math.min(1.0f, delta * speed);
                if (Math.abs(hoverAlpha - targetAlpha) < 0.01f) hoverAlpha = targetAlpha;
            }

            int finalBgAlpha = (int)( (Mth.lerp(hoverAlpha, 180, 100)) * this.alpha );
            Color bgColor = (this.isHoveredOrFocused() || this.isFocused()) ? new Color(255, 255, 255, finalBgAlpha) : new Color(30, 30, 36, finalBgAlpha);

            Color[] colors = TitleScreen.getThemeRotatedColors(2.5f, this.alpha);

            StencilUtil.initStencilToWrite();
            RenderUtil.drawRoundedRect(guiGraphics, (float)getX() + 0.5f, (float)getY() + 0.5f, (float)width - 1f, (float)height - 1f, 4.0f, bgColor);
            StencilUtil.readStencilBuffer(0);
            GlowUtil.drawGlowGradient2(guiGraphics, (float)getX(), (float)getY(), (float)width, (float)height, 8, colors[0], colors[1], colors[2], colors[3]);
            StencilUtil.uninitStencilBuffer();
            
            RenderUtil.drawRoundedRect(guiGraphics, (float)getX(), (float)getY(), (float)width, (float)height, 4.0f, new Color(0, 0, 0, (int)(200 * this.alpha)));
            
            String text = this.getValue();
            boolean isEmpty = text.isEmpty();
            String displayString = isEmpty ? "Change name" : text;

            int tc = (isEmpty && !this.isFocused()) ? 120 : (int)Mth.lerp(hoverAlpha, 180, 255);
            int textCol = new Color(tc, tc, tc, (int)(255 * this.alpha)).getRGB();

            if (selectedPaletteIndex < 0 || selectedPaletteIndex >= PALETTE.length) {
                selectedPaletteIndex = 0;
            }
            Color paletteThemeColor = PALETTE[selectedPaletteIndex];
            Color iconColor = new Color(paletteThemeColor.getRed(), paletteThemeColor.getGreen(), paletteThemeColor.getBlue(), (int)(255 * this.alpha));

            float iconSize = 12.0f;
            float iconX = getX() + width - iconSize - 8.0f;
            float iconY = getY() + (height - iconSize) / 2.0f;

            if (this.icon != null) {
                RenderUtil.drawImage(guiGraphics, this.icon, iconX, iconY, iconSize, iconSize, iconColor);
            }

            float fontSize = 8.0f;
            float textY = getY() + (height - fontSize) / 2.0f - 2.5f;
            
            if (this.isFocused() && (System.currentTimeMillis() / 300) % 2 == 0) {
                displayString += "_";
            }
            
            b.fontManager.TAHOMA[2].drawString(guiGraphics, displayString, getX() + 5, textY, textCol, 10);
        }
    }

    private static class CustomRoundedButton extends Button {
        private float hoverAlpha = 0;
        private long lastRenderTime = Util.getMillis();
        private final ResourceLocation icon;
        private final boolean isMultiplayer;

        public CustomRoundedButton(int x, int y, int width, int height, Component message, ResourceLocation icon, boolean isMultiplayer, OnPress onPress) {
            super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
            this.icon = icon;
            this.isMultiplayer = isMultiplayer;
        }

        @Override
        public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
            long now = Util.getMillis();
            float delta = (now - lastRenderTime) / 1000.0f;
            lastRenderTime = now;

            float targetAlpha = this.isHoveredOrFocused() ? 1.0f : 0.0f;
            if (hoverAlpha != targetAlpha) {
                float speed = 4.0f; 
                hoverAlpha += (targetAlpha - hoverAlpha) * Math.min(1.0f, delta * speed);
                if (Math.abs(hoverAlpha - targetAlpha) < 0.01f) hoverAlpha = targetAlpha;
            }

            int finalBgAlpha = (int)( (Mth.lerp(hoverAlpha, 180, 100)) * this.alpha );
            Color bgColor = this.isHoveredOrFocused() ? new Color(255, 255, 255, finalBgAlpha) : new Color(30, 30, 36, finalBgAlpha);
            if (!this.active) bgColor = new Color(15, 15, 18, (int)(140 * this.alpha));

            Color[] colors = TitleScreen.getThemeRotatedColors(2.5f, this.alpha);

            StencilUtil.initStencilToWrite();
            RenderUtil.drawRoundedRect(guiGraphics, (float)getX() + 0.5f, (float)getY() + 0.5f, (float)width - 1f, (float)height - 1f, 6.0f, bgColor);
            StencilUtil.readStencilBuffer(0);
            GlowUtil.drawGlowGradient2(guiGraphics, (float)getX(), (float)getY(), (float)width, (float)height, 9, colors[0], colors[1], colors[2], colors[3]);
            StencilUtil.uninitStencilBuffer();
            
            RenderUtil.drawRoundedRect(guiGraphics, (float)getX(), (float)getY(), (float)width, (float)height, 6.0f, new Color(0, 0, 0, (int)(150 * this.alpha)));
            
            String text = this.getMessage().getString();
            int tc = !this.active ? 255 : (int)Mth.lerp(hoverAlpha, 180, 255);
            int textCol = new Color(tc, tc, tc, (int)(255 * this.alpha)).getRGB();

            if (selectedPaletteIndex < 0 || selectedPaletteIndex >= PALETTE.length) {
                selectedPaletteIndex = 0;
            }
            Color paletteThemeColor = PALETTE[selectedPaletteIndex];
            Color iconColor = !this.active ? new Color(100, 100, 100, (int)(180 * this.alpha)) : new Color(paletteThemeColor.getRed(), paletteThemeColor.getGreen(), paletteThemeColor.getBlue(), (int)(255 * this.alpha));

            float iconSize = 12.0f;
            boolean hasText = !text.isEmpty();
            float iconX = hasText ? getX() + width - iconSize - 8.0f : getX() + (width - iconSize) / 2.0f;
            float iconY = getY() + (height - iconSize) / 2.0f;

            if (this.icon != null) {
                if (this.isMultiplayer) {
                    RenderUtil.drawImage(guiGraphics, this.icon, iconX + 0.0f, iconY - 0.0f, iconSize, iconSize, iconColor);
                } else {
                    RenderUtil.drawImage(guiGraphics, this.icon, iconX, iconY, iconSize, iconSize, iconColor);
                }
            }

            if (hasText) {
                float fontSize = 8.0f;
                float textY = getY() + (height - fontSize) / 2.0f - 2.5f;
                b.fontManager.TAHOMA[2].drawString(guiGraphics, text, getX() + 5, textY, textCol, 10);
            }
        }
    }
}