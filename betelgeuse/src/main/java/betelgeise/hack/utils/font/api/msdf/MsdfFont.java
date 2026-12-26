package betelgeise.hack.utils.font.api.msdf;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.ArrayList;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import com.jhlabs.image.GaussianFilter;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.systems.RenderSystem;
import betelgeise.hack.utils.IMinecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.CoreShaders;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import betelgeise.hack.utils.ResourceUtil;
import com.google.gson.Gson;

public final class MsdfFont implements IMinecraft {
	public static final class GlowTexture {
		public final ResourceLocation location;
		public final float width;
		public final float height;
		public final float offsetX;
		public final float offsetY;

		private GlowTexture(ResourceLocation location, float width, float height, float offsetX, float offsetY) {
			this.location = location;
			this.width = width;
			this.height = height;
			this.offsetX = offsetX;
			this.offsetY = offsetY;
		}
	}

	private static final int GLOW_CACHE_LIMIT = 96;
	private static int glowCounter = 0;
	private static final Map<String, GlowTexture> GLOW_CACHE = new LinkedHashMap<String, GlowTexture>(64, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<String, GlowTexture> eldest) {
			if (size() > GLOW_CACHE_LIMIT) {
				mc.getTextureManager().release(eldest.getValue().location);
				return true;
			}
			return false;
		}
	};

	private final String name;
	private final AbstractTexture texture;
	private final FontData.AtlasData atlas;
	private final FontData.MetricsData metrics;
	private final Map<Integer, MsdfGlyph> glyphs;
	private final Map<Integer, Map<Integer, Float>> kernings;
	private final int[] atlasPixels;
	private final int atlasPixelsWidth;
	private final int atlasPixelsHeight;
	private final boolean msdf;
	private final int[] colorCode = new int[32];

	private MsdfFont(String name, AbstractTexture texture, FontData.AtlasData atlas, FontData.MetricsData metrics, Map<Integer, MsdfGlyph> glyphs, Map<Integer, Map<Integer, Float>> kernings, int[] atlasPixels, int atlasPixelsWidth, int atlasPixelsHeight, boolean msdf) {
		this.name = name;
		this.texture = texture;
		this.atlas = atlas;
		this.metrics = metrics;
		this.glyphs = glyphs;
		this.kernings = kernings;
		this.atlasPixels = atlasPixels;
		this.atlasPixelsWidth = atlasPixelsWidth;
		this.atlasPixelsHeight = atlasPixelsHeight;
		this.msdf = msdf;
		this.setupMinecraftColorcodes();
	}

	public int getTextureId() {
		return this.texture.getId();
	}
	
	public void applyGlyphs(Matrix4f matrix, VertexConsumer consumer, String text, float size, float thickness, float spacing, float x, float y, float z, int color) {
		if (MsdfGlyph.gradient != null) {
			setGradientBounds(text, size, thickness + spacing, x, y);
		}
		int prevChar = -1;
		for (int i = 0; i < text.length(); i++) {
			int _char = (int) text.charAt(i);
			if (String.valueOf((char)_char).equals("\u00a7")) {
				int colorIndex = "0123456789abcdefklmnor".indexOf(text.charAt(i + 1));
				if(colorIndex >= 0 && colorIndex < 32) {
					color = new Color(this.colorCode[colorIndex] >> 16 & 0xFF, this.colorCode[colorIndex] >> 8 & 0xFF, this.colorCode[colorIndex] & 0xFF, color >> 24 & 0xFF).hashCode();
				}
				i++;
				continue;
			}
			MsdfGlyph glyph = this.glyphs.get(_char);
			if (glyph == null) continue;
			Map<Integer, Float> kerning = this.kernings.get(prevChar);
			if (kerning != null) {
				x += kerning.getOrDefault(_char, 0.0f) * size;
			}
			x += glyph.apply(matrix, consumer, size, x, y, z, color) + thickness + spacing;
			prevChar = _char;
		}
	}
	
	private void setGradientBounds(String text, float size, float gap, float x, float y) {
		float min = Float.MAX_VALUE;
		float max = -Float.MAX_VALUE;
		for (int i = 0; i < text.length(); i++) {
			MsdfGlyph glyph = this.glyphs.get((int) text.charAt(i));
			if (glyph == null || glyph.getPlaneHeight() <= 0) continue;
			float glyphTop = y - glyph.getTopPosition() * size;
			min = Math.min(min, glyphTop);
			max = Math.max(max, glyphTop + glyph.getPlaneHeight() * size);
		}
		MsdfGlyph.left = x;
		MsdfGlyph.top = min;
		MsdfGlyph.spanX = Math.max(1.0f, getWidth(text, size) + gap * (text.length() - 1));
		MsdfGlyph.spanY = Math.max(1.0f, max - min);
	}

	public float getWidth(String text, float size) {
		int prevChar = -1;
		float width = 0.0f;
		for (int i = 0; i < text.length(); i++) {
			int _char = (int) text.charAt(i);
			if (String.valueOf((char)_char).equals("\u00a7")) {
				i++;
				continue;
			}
			MsdfGlyph glyph = this.glyphs.get(_char);
			if (glyph == null) continue;
			Map<Integer, Float> kerning = this.kernings.get(prevChar);
			if (kerning != null) {
				width += kerning.getOrDefault(_char, 0.0f) * size;
			}
			width += glyph.getWidth(size);
			prevChar = _char;
		}
		return width;
	}

	public void drawGlow(GuiGraphics gg, String text, float size, float spacing, float x, float y, int color, int radius, float strength) {
		if (text == null || text.isEmpty() || radius <= 0 || size <= 0.0f || this.atlasPixels == null) return;
		float scale = Math.max(1.0f, (float) mc.getWindow().getGuiScale());
		String key = System.identityHashCode(this) + "|" + text + "|" + size + "|" + spacing + "|" + radius + "|" + strength + "|" + scale;
		GlowTexture glow = GLOW_CACHE.get(key);
		if (glow == null) {
			glow = createGlow(text, size, spacing, radius, strength, scale);
			if (glow == null) return;
			GLOW_CACHE.put(key, glow);
		}

		float baseY = y + this.metrics.baselineHeight() * size;

		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableCull();
		RenderSystem.setShaderTexture(0, mc.getTextureManager().getTexture(glow.location).getId());
		RenderSystem.setShader(CoreShaders.POSITION_TEX_COLOR);

		gg.pose().pushPose();
		Matrix4f m = gg.pose().last().pose();
		float qx = x + glow.offsetX;
		float qy = baseY + glow.offsetY;
		BufferBuilder b = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		b.addVertex(m, qx, qy, 0).setUv(0, 0).setColor(color);
		b.addVertex(m, qx, qy + glow.height, 0).setUv(0, 1).setColor(color);
		b.addVertex(m, qx + glow.width, qy + glow.height, 0).setUv(1, 1).setColor(color);
		b.addVertex(m, qx + glow.width, qy, 0).setUv(1, 0).setColor(color);
		BufferUploader.drawWithShader(b.buildOrThrow());
		gg.pose().popPose();

		RenderSystem.setShaderTexture(0, 0);
		RenderSystem.enableCull();
		RenderSystem.disableBlend();
	}
	private GlowTexture createGlow(String text, float size, float spacing, int radius, float strength, float scale) {
		MsdfGlyph[] placed = new MsdfGlyph[text.length()];
		float[] placedX = new float[text.length()];
		int count = 0;
		float cursor = 0.0f;
		int prevChar = -1;
		for (int i = 0; i < text.length(); i++) {
			int _char = (int) text.charAt(i);
			if (_char == 0x00A7) {
				i++;
				continue;
			}
			MsdfGlyph glyph = this.glyphs.get(_char);
			if (glyph == null) continue;
			Map<Integer, Float> kerning = this.kernings.get(prevChar);
			if (kerning != null) {
				cursor += kerning.getOrDefault(_char, 0.0f) * size;
			}
			placed[count] = glyph;
			placedX[count] = cursor;
			count++;
			cursor += glyph.getWidth(size) + spacing;
			prevChar = _char;
		}
		if (count == 0) return null;

		float minX = Float.MAX_VALUE;
		float maxX = -Float.MAX_VALUE;
		float minY = Float.MAX_VALUE;
		float maxY = -Float.MAX_VALUE;
		for (int i = 0; i < count; i++) {
			MsdfGlyph g = placed[i];
			float top = -g.getTopPosition() * size;
			minX = Math.min(minX, placedX[i]);
			maxX = Math.max(maxX, placedX[i] + g.getPlaneWidth() * size);
			minY = Math.min(minY, top);
			maxY = Math.max(maxY, top + g.getPlaneHeight() * size);
		}

		float blurPx = Math.max(1.0f, radius * scale);
		int marginPx = (int) Math.ceil(blurPx * 2.5f + 1.0f);
		int w = Math.min(4096, (int) Math.ceil((maxX - minX) * scale) + marginPx * 2);
		int h = Math.min(4096, (int) Math.ceil((maxY - minY) * scale) + marginPx * 2);
		if (w <= 0 || h <= 0) return null;

		float[] mask = new float[w * h];
		float atlasRange = this.atlas != null ? this.atlas.range() : 0.0f;

		for (int i = 0; i < count; i++) {
			MsdfGlyph g = placed[i];
			float dw = g.getPlaneWidth() * size * scale;
			float dh = g.getPlaneHeight() * size * scale;
			if (dw <= 0.0f || dh <= 0.0f) continue;
			float dx0 = marginPx + (placedX[i] - minX) * scale;
			float dy0 = marginPx + (-g.getTopPosition() * size - minY) * scale;
			float uSpan = g.getMaxU() - g.getMinU();
			float vSpan = g.getMaxV() - g.getMinV();
			float glyphAtlasPx = Math.max(1.0f, Math.abs(uSpan) * this.atlasPixelsWidth);
			float pxRange = this.msdf ? Math.max(1.0f, atlasRange * dw / glyphAtlasPx) : 1.0f;

			int ix0 = Math.max(0, (int) Math.floor(dx0));
			int ix1 = Math.min(w - 1, (int) Math.ceil(dx0 + dw));
			int iy0 = Math.max(0, (int) Math.floor(dy0));
			int iy1 = Math.min(h - 1, (int) Math.ceil(dy0 + dh));

			for (int iy = iy0; iy <= iy1; iy++) {
				float tv = Math.max(0.0f, Math.min(1.0f, (iy + 0.5f - dy0) / dh));
				float v = g.getMinV() + vSpan * tv;
				for (int ix = ix0; ix <= ix1; ix++) {
					float tu = Math.max(0.0f, Math.min(1.0f, (ix + 0.5f - dx0) / dw));
					float u = g.getMinU() + uSpan * tu;
					float sample = sampleAtlas(u * this.atlasPixelsWidth, v * this.atlasPixelsHeight);
					float a;
					if (this.msdf) {
						a = (sample - 0.5f) * pxRange + 0.5f;
					} else {
						a = sample;
					}
					a = Math.max(0.0f, Math.min(1.0f, a));
					int idx = iy * w + ix;
					if (a > mask[idx]) mask[idx] = a;
				}
			}
		}

		BufferedImage original = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		int[] argb = new int[w * h];
		for (int i = 0; i < argb.length; i++) {
			int a = Math.max(0, Math.min(255, Math.round(mask[i] * 255.0f)));
			argb[i] = (a << 24) | 0x00FFFFFF;
		}
		original.setRGB(0, 0, w, h, argb, 0, w);

		GaussianFilter filter = new GaussianFilter(blurPx);
		BufferedImage blurred = filter.filter(original, null);

		NativeImage ni = new NativeImage(NativeImage.Format.RGBA, w, h, false);
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int a = (blurred.getRGB(x, y) >> 24) & 0xFF;
				a = Math.max(0, Math.min(255, Math.round(a * strength)));
				ni.setPixel(x, y, (a << 24) | 0x00FFFFFF);
			}
		}

		DynamicTexture dyn = new DynamicTexture(ni);
		ResourceLocation loc = ResourceLocation.fromNamespaceAndPath("hack", "glow/text_" + glowCounter++);
		mc.getTextureManager().register(loc, dyn);

		return new GlowTexture(loc, w / scale, h / scale, minX - marginPx / scale, minY - marginPx / scale);
	}

	private float texel(int x, int y) {
		x = Math.max(0, Math.min(this.atlasPixelsWidth - 1, x));
		y = Math.max(0, Math.min(this.atlasPixelsHeight - 1, y));
		int p = this.atlasPixels[y * this.atlasPixelsWidth + x];
		if (this.msdf) {
			float r = ((p >> 16) & 0xFF) / 255.0f;
			float g = ((p >> 8) & 0xFF) / 255.0f;
			float b = (p & 0xFF) / 255.0f;
			return Math.max(Math.min(r, g), Math.min(Math.max(r, g), b));
		}
		return ((p >> 24) & 0xFF) / 255.0f;
	}

	private float sampleAtlas(float fx, float fy) {
		float x = fx - 0.5f;
		float y = fy - 0.5f;
		int x0 = (int) Math.floor(x);
		int y0 = (int) Math.floor(y);
		float tx = x - x0;
		float ty = y - y0;
		float a = texel(x0, y0);
		float b = texel(x0 + 1, y0);
		float c = texel(x0, y0 + 1);
		float d = texel(x0 + 1, y0 + 1);
		return (a + (b - a) * tx) * (1.0f - ty) + (c + (d - c) * tx) * ty;
	}
	
	public String getName() {
		return this.name;
	}
	
	public FontData.AtlasData getAtlas() {
		return this.atlas;
	}
	
	public FontData.MetricsData getMetrics() {
		return this.metrics;
	}
	
	public static MsdfFont.Builder builder() {
		return new Builder();
	}
	
	public static class Builder {
		private String name = "?";
		private ResourceLocation dataIdentifer;
		private ResourceLocation atlasIdentifier;
		private String ttfPath = null;
		private float ttfSize = 32.0f;
		
		private Builder() {}
		
		public MsdfFont.Builder name(String name) {
			this.name = name;
			return this;
		}

		public MsdfFont.Builder fromPath(String path) {
			this.dataIdentifer = ResourceLocation.withDefaultNamespace(path + ".json");
			this.atlasIdentifier = ResourceLocation.withDefaultNamespace(path + ".png");
			return this;
		}

		public MsdfFont.Builder fromTtf(String path, float size) {
			this.ttfPath = path + ".ttf";
			this.ttfSize = size;
			return this;
		}
		
		public MsdfFont.Builder data(String dataFileName) {
			this.dataIdentifer = ResourceLocation.withDefaultNamespace(dataFileName + ".json");
			return this;
		}
		
		public MsdfFont.Builder atlas(String atlasFileName) {
			this.atlasIdentifier = ResourceLocation.withDefaultNamespace(atlasFileName + ".png");
			return this;
		}
		
		public MsdfFont build() {
			if (ttfPath != null) {
				return buildFromTtf();
			}
			FontData data = ResourceUtil.fromJsonToInstance(this.dataIdentifer, FontData.class);
			AbstractTexture texture = mc.getTextureManager().getTexture(this.atlasIdentifier);
			if (data == null) {
				throw new RuntimeException("Failed to read font data file: " + this.dataIdentifer.toString());
			}
			RenderSystem.recordRenderCall(() -> texture.setFilter(true, false));
			float aWidth = data.atlas().width();
			float aHeight = data.atlas().height();
			Map<Integer, MsdfGlyph> glyphs = data.glyphs().stream()
					.collect(Collectors.toMap(
							FontData.GlyphData::unicode,
							(glyphData) -> new MsdfGlyph(glyphData, aWidth, aHeight)
					));
			Map<Integer, Map<Integer, Float>> kernings = new HashMap<>();
			data.kernings().forEach((kerning) -> {
				Map<Integer, Float> map = kernings.computeIfAbsent(kerning.leftChar(), k -> new HashMap<>());
				map.put(kerning.rightChar(), kerning.advance());
			});

			int[] pixels = null;
			int pw = 0;
			int ph = 0;
			try (InputStream is = mc.getResourceManager().getResource(this.atlasIdentifier).get().open()) {
				BufferedImage atlasImage = ImageIO.read(is);
				if (atlasImage != null) {
					pw = atlasImage.getWidth();
					ph = atlasImage.getHeight();
					pixels = atlasImage.getRGB(0, 0, pw, ph, null, 0, pw);
				}
			} catch (Exception ignored) {
			}

			return new MsdfFont(this.name, texture, data.atlas(), data.metrics(), glyphs, kernings, pixels, pw, ph, true);
		}

		private MsdfFont buildFromTtf() {
			try {
				InputStream stream = mc.getResourceManager().getResource(ResourceLocation.withDefaultNamespace(ttfPath)).get().open();
				Font font = Font.createFont(Font.TRUETYPE_FONT, stream).deriveFont(ttfSize);
				
				int atlasSize = 1024;
				BufferedImage img = new BufferedImage(atlasSize, atlasSize, BufferedImage.TYPE_INT_ARGB);
				Graphics2D g = img.createGraphics();
				g.setFont(font);
				g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				FontMetrics fm = g.getFontMetrics();

				FontData data = new FontData();
				data.setAtlas(new FontData.AtlasData(0, atlasSize, atlasSize));
				data.setMetrics(new FontData.MetricsData((float)fm.getHeight() / ttfSize, (float)fm.getAscent() / ttfSize, (float)fm.getDescent() / ttfSize));
				data.setGlyphs(new ArrayList<>());
				data.setKernings(new ArrayList<>());

				int x = 2, y = 2;
				int h = fm.getHeight();

				List<Integer> unicodesToLoad = new ArrayList<>();				
				for (int i = 32; i < 1100; i++) {
					unicodesToLoad.add(i);
				}			
				for (int i = 0xE000; i < 0xF300; i++) {
					unicodesToLoad.add(i);
				}

				for (int i : unicodesToLoad) {
					char c = (char) i;
					if (!font.canDisplay(c)) continue;
					
					int w = fm.charWidth(c);
					if (w <= 0) w = 1;
					
					if (x + w >= atlasSize) {
						x = 2;
						y += h + 2;
					}
					
					if (y + h >= atlasSize) {
						break;
					}

					g.drawString(String.valueOf(c), x, y + fm.getAscent());

					FontData.GlyphData gd = new FontData.GlyphData();
					gd.setUnicode(i);
					gd.setAdvance((float)w / ttfSize);
					gd.setAtlasBounds(new FontData.BoundsData(x, y + h, x + w, y));
					gd.setPlaneBounds(new FontData.BoundsData(0, (float)fm.getAscent() / ttfSize, (float)w / ttfSize, -(float)fm.getDescent() / ttfSize));
					data.glyphs().add(gd);

					x += w + 2;
				}
				g.dispose();

				int[] pixels = img.getRGB(0, 0, atlasSize, atlasSize, null, 0, atlasSize);

				NativeImage nativeImage = new NativeImage(atlasSize, atlasSize, false);
				for(int cy = 0; cy < atlasSize; cy++) {
					for(int cx = 0; cx < atlasSize; cx++) {
						nativeImage.setPixel(cx, cy, img.getRGB(cx, cy));
					}
				}
				
				DynamicTexture dynamicTexture = new DynamicTexture(nativeImage);
				ResourceLocation loc = ResourceLocation.withDefaultNamespace("dynamic/font_" + name.toLowerCase() + "_" + (int)ttfSize);
				mc.getTextureManager().register(loc, dynamicTexture);
				AbstractTexture texture = mc.getTextureManager().getTexture(loc);

				float aWidth = data.atlas().width();
				float aHeight = data.atlas().height();
				Map<Integer, MsdfGlyph> glyphs = data.glyphs().stream()
						.collect(Collectors.toMap(
								FontData.GlyphData::unicode,
								(glyphData) -> new MsdfGlyph(glyphData, aWidth, aHeight)
						));
				Map<Integer, Map<Integer, Float>> kernings = new HashMap<>();
				return new MsdfFont(this.name, texture, data.atlas(), data.metrics(), glyphs, kernings, pixels, atlasSize, atlasSize, false);
			} catch (Exception e) {
				throw new RuntimeException("Failed to load TTF font: " + ttfPath, e);
			}
		}
	}

	private void setupMinecraftColorcodes() {
		for (int index = 0; index < 32; ++index) {
			int noClue = (index >> 3 & 1) * 85;
			int red = (index >> 2 & 1) * 170 + noClue;
			int green = (index >> 1 & 1) * 170 + noClue;
			int blue = (index >> 0 & 1) * 170 + noClue;
			if (index == 6) red += 85;
			if (index >= 16) {
				red /= 4;
				green /= 4;
				blue /= 4;
			}
			this.colorCode[index] = (red & 0xFF) << 16 | (green & 0xFF) << 8 | blue & 0xFF;
		}
	}
}