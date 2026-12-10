package io.github.seraphina.nyx.client.utility.render;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.renderer.texture.AbstractTexture;
import org.lwjgl.opengl.GL11;
public final class TextureView implements AutoCloseable {
    private final int id;
    private final int width;
    private final int height;
    private final boolean owned;
    private boolean closed;
    private TextureView(int id, int width, int height, boolean owned) {
        this.id = id; this.width = width; this.height = height; this.owned = owned;
    }
    public static TextureView of(AbstractTexture texture) {
        GlStateManager._bindTexture(texture.getId());
        return new TextureView(texture.getId(), GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH), GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT), false);
    }
    public static TextureView of(RenderTarget target) { return new TextureView(target.getColorTextureId(), target.width, target.height, false); }
    public static TextureView create(int width, int height) {
        int id = GlStateManager._genTexture();
        GlStateManager._bindTexture(id);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, width, height, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (java.nio.ByteBuffer)null);
        return new TextureView(id, width, height, true);
    }
    public int glId() { return id; }
    public int getWidth(int level) { return Math.max(1, width >> level); }
    public int getHeight(int level) { return Math.max(1, height >> level); }
    public boolean isClosed() { return closed; }
    public TextureView texture() { return this; }
    public void filter(boolean linear) {
        GlStateManager._bindTexture(id);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, linear ? GL11.GL_LINEAR : GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, linear ? GL11.GL_LINEAR : GL11.GL_NEAREST);
    }
    @Override
    public void close() { if (owned && !closed) GlStateManager._deleteTexture(id); closed = true; }
}
