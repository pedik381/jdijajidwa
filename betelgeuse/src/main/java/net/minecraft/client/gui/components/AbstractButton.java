package net.minecraft.client.gui.components;

import java.awt.Color;

import betelgeise.hack.b;
import betelgeise.hack.clickGui.ClickGui;
import betelgeise.hack.utils.GlowUtil;
import betelgeise.hack.utils.RenderUtil;
import betelgeise.hack.utils.StencilUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.CommonInputs;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public abstract class AbstractButton extends AbstractWidget {
    protected static final int TEXT_MARGIN = 2;
    private static final WidgetSprites SPRITES = new WidgetSprites(
        ResourceLocation.withDefaultNamespace("widget/button"),
        ResourceLocation.withDefaultNamespace("widget/button_disabled"),
        ResourceLocation.withDefaultNamespace("widget/button_highlighted")
    );

    public AbstractButton(int p_93365_, int p_93366_, int p_93367_, int p_93368_, Component p_93369_) {
        super(p_93365_, p_93366_, p_93367_, p_93368_, p_93369_);
    }

    public abstract void onPress();

    @Override
    protected void renderWidget(GuiGraphics p_281670_, int p_282682_, int p_281714_, float p_282542_) {
        float speed = 16.0f; 
        float angle = (System.currentTimeMillis() % (int)(360 * speed)) / speed;
        Color[] themeColors = ClickGui.getCurrentTheme().getRotated(angle);
        
        Color[] colors = new Color[4];
        for (int i = 0; i < 4; i++) {
            colors[i] = new Color(themeColors[i].getRed(), themeColors[i].getGreen(), themeColors[i].getBlue(), (int) (themeColors[i].getAlpha()));
        }
        GlowUtil.drawGlowGradient2(p_281670_, this.getX(),
                this.getY(),
                this.getWidth(),
                this.getHeight(), 9, colors[0], colors[1], colors[2], colors[3]);
        RenderUtil.drawRoundedRect(p_281670_, this.getX(),
                this.getY(),
                this.getWidth(),
                this.getHeight(), 6, new Color(0, 0, 0, 100));
        
        int color = (this.active ? 16777215 : 10526880) | (Mth.ceil(this.alpha * 255.0F) << 24);
        this.renderString(p_281670_, Minecraft.getInstance().font, color);
    }

    public void renderString(GuiGraphics p_283366_, Font p_283054_, int p_281656_) {
        b.fontManager.BENZIN[2].drawString(p_283366_, this.getMessage().getString(), this.getX() + (this.getWidth() - b.fontManager.BENZIN[2].getStringWidth(this.getMessage().getString())) / 2.0f, this.getY() + (this.getHeight() - 14) / 2.0f, p_281656_, 8.5f);
    }

    @Override
    public void onClick(double p_93371_, double p_93372_) {
        this.onPress();
    }

    @Override
    public boolean keyPressed(int p_93374_, int p_93375_, int p_93376_) {
        if (!this.active || !this.visible) {
            return false;
        } else if (CommonInputs.selected(p_93374_)) {
            this.playDownSound(Minecraft.getInstance().getSoundManager());
            this.onPress();
            return true;
        } else {
            return false;
        }
    }
}