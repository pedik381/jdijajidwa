package betelgeise.hack.utils.font.api.msdf;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import java.awt.Color;

public final class MsdfGlyph {
	private final int code;
	private final float minU, maxU, minV, maxV;
	private final float advance, topPosition, width, height;
	public static Color[] gradient;
	static float left, top, spanX, spanY;
	
	public MsdfGlyph(FontData.GlyphData data, float atlasWidth, float atlasHeight) {
		this.code = data.unicode();
		this.advance = data.advance();
		
		FontData.BoundsData atlasBounds = data.atlasBounds();

		if (atlasBounds != null) {
			this.minU = atlasBounds.left() / atlasWidth;
			this.maxU = atlasBounds.right() / atlasWidth;
			this.minV = 1.0F - atlasBounds.top() / atlasHeight;
			this.maxV = 1.0F - atlasBounds.bottom() / atlasHeight;
		} else {
			this.minU = this.maxU = this.minV = this.maxV = 0.0f;
		}

		FontData.BoundsData planeBounds = data.planeBounds();

		if (planeBounds != null) {
			this.width = planeBounds.right() - planeBounds.left();
			this.height = planeBounds.top() - planeBounds.bottom();
			this.topPosition = planeBounds.top();
		} else {
			this.width = this.height = this.topPosition = 0.0f;
		}
	}
	
	public float apply(Matrix4f matrix, VertexConsumer consumer, float size, float x, float y, float z, int color) {
		y -= this.topPosition * size;

		float width = this.width * size;
		float height = this.height * size;

		consumer.addVertex(matrix, x, y, z).setUv(this.minU, this.minV).setColor(colorAt(x, y, color));
		consumer.addVertex(matrix, x, y + height, z).setUv(this.minU, this.maxV).setColor(colorAt(x, y + height, color));
		consumer.addVertex(matrix, x + width, y + height, z).setUv(this.maxU, this.maxV).setColor(colorAt(x + width, y + height, color));
		consumer.addVertex(matrix, x + width, y, z).setUv(this.maxU, this.minV).setColor(colorAt(x + width, y, color));
		
		return this.advance * size;
	}
	
	private static int colorAt(float x, float y, int color) {
		if (gradient == null) return color;
		float u = Math.max(0.0f, Math.min(1.0f, (x - left) / spanX));
		float v = Math.max(0.0f, Math.min(1.0f, (y - top) / spanY));
		int bottomColor = mix(gradient[0].getRGB(), gradient[2].getRGB(), u);
		int topColor = mix(gradient[1].getRGB(), gradient[3].getRGB(), u);
		return mix(topColor, bottomColor, v);
	}

	private static int mix(int a, int b, float t) {
		int result = 0;
		for (int shift = 0; shift < 32; shift += 8) {
			int from = a >>> shift & 0xFF;
			int to = b >>> shift & 0xFF;
			result |= Math.round(from + (to - from) * t) << shift;
		}
		return result;
	}

	public float getWidth(float size) {
		return this.advance * size;
	}

	public int getCharCode() {
		return code;
	}

	public float getMinU() {
		return minU;
	}

	public float getMaxU() {
		return maxU;
	}

	public float getMinV() {
		return minV;
	}

	public float getMaxV() {
		return maxV;
	}

	public float getPlaneWidth() {
		return width;
	}

	public float getPlaneHeight() {
		return height;
	}

	public float getTopPosition() {
		return topPosition;
	}
}