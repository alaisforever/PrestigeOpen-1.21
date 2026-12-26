package dev.zprestige.prestige.client.shader;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.zprestige.prestige.client.module.impl.visuals.ShaderESP;
import dev.zprestige.prestige.client.shader.impl.EspBlurShader;
import dev.zprestige.prestige.client.shader.impl.EspOutlineShader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.Entity;
import java.awt.Color;
import java.util.function.Predicate;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

public final class ShaderEspRenderer implements AutoCloseable {
    private static boolean capturing;
    private static Framebuffer captureTarget;
    private final EspBlurShader blurShader = new EspBlurShader();
    private final EspOutlineShader outlineShader = new EspOutlineShader();
    private Framebuffer mask;
    private Framebuffer blurX;
    private Framebuffer blurY;
    private BufferAllocator outlineBuffer;
    private VertexConsumerProvider.Immediate outlines;

    public static boolean isCapturing() {
        return capturing;
    }

    public static Framebuffer getCaptureTarget() {
        return captureTarget;
    }

    public void render(ShaderESP module, MatrixStack matrices, Camera camera, float tickDelta, Frustum frustum) {
        render(new Options(module.glow.getObject(),module.glowRadius.getObject(),module.thickness.getObject(),
                module.glowStrength.getObject(),module.color.getObject(),0,1,5),matrices,camera,tickDelta,frustum,
                entity -> entity instanceof PlayerEntity);
    }

    public record Options(boolean glow,int radius,int thickness,float strength,Color color,float fill,float core,int quality){}

    public void render(Options options, MatrixStack matrices, Camera camera, float tickDelta, Frustum frustum,Predicate<Entity> targets) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null || capturing || blurShader.backingProgram == null
                || outlineShader.backingProgram == null || mc.getWindow().getFramebufferWidth() < 1
                || mc.getWindow().getFramebufferHeight() < 1) return;
        boolean hasPlayers = false;
        for(Entity entity:mc.world.getEntities())if(targets.test(entity)&&eligible(entity,camera,frustum)){hasPlayers=true;break;}
        if (!hasPlayers) return;
        ensureTargets(mc.getWindow().getFramebufferWidth(), mc.getWindow().getFramebufferHeight(),options.quality());

        ShaderProgram previousShader = RenderSystem.getShader();
        int texture0 = RenderSystem.getShaderTexture(0);
        int texture1 = RenderSystem.getShaderTexture(1);
        float[] previousColor = RenderSystem.getShaderColor().clone();
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int srcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        int dstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        int dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        try {
            mask.clear(MinecraftClient.IS_SYSTEM_MAC);
            mask.beginWrite(true);
            captureTarget = mask;
            capturing = true;
            VertexConsumerProvider consumers = layer -> layer.isOutline()
                    ? new MaskConsumer(outlines.getBuffer(layer))
                    : layer.getAffectedOutline().<VertexConsumer>map(outline -> new MaskConsumer(outlines.getBuffer(outline)))
                    .orElse(DiscardingConsumer.INSTANCE);
            Vec3d cameraPos = camera.getPos();
            for (Entity player : mc.world.getEntities()) {
                if (!targets.test(player)||!eligible(player, camera, frustum)) continue;
                var renderer = mc.getEntityRenderDispatcher().getRenderer(player);
                Vec3d offset = renderer.getPositionOffset(player, tickDelta);
                double x = MathHelper.lerp(tickDelta, player.lastRenderX, player.getX()) - cameraPos.x + offset.x;
                double y = MathHelper.lerp(tickDelta, player.lastRenderY, player.getY()) - cameraPos.y + offset.y;
                double z = MathHelper.lerp(tickDelta, player.lastRenderZ, player.getZ()) - cameraPos.z + offset.z;
                matrices.push();
                try {
                    matrices.translate(x, y, z);
                    renderer.render(player, MathHelper.lerpAngleDegrees(tickDelta, player.prevYaw, player.getYaw()),
                            tickDelta, matrices, consumers, LightmapTextureManager.MAX_LIGHT_COORDINATE);
                } finally {
                    matrices.pop();
                }
            }
            outlines.draw();
            capturing = false;
            captureTarget = null;

            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.disableBlend();
            if (options.glow()) {
                int radius = Math.max(1, Math.min(24, options.radius()));
                blurX.beginWrite(true);
                blurShader.configure(mask.getColorAttachment(), 1.0f / mask.textureWidth, 0, radius);
                fullscreen();
                blurY.beginWrite(true);
                blurShader.configure(blurX.getColorAttachment(), 0, 1.0f / blurX.textureHeight, Math.max(1, (radius + 1) / 2));
                fullscreen();
            }
            mc.getFramebuffer().beginWrite(true);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            outlineShader.configure(mask.getColorAttachment(), options.glow() ? blurY.getColorAttachment() : mask.getColorAttachment(),
                    mask.textureWidth, mask.textureHeight, Math.max(0, Math.min(6, options.thickness())),
                    options.glow() ? Math.max(0, Math.min(4, options.strength())) : 0, options.color(),options.fill(),options.core());
            fullscreen();
        } finally {
            capturing = false;
            captureTarget = null;
            mc.getFramebuffer().beginWrite(true);
            if (depth) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
            if (cull) RenderSystem.enableCull(); else RenderSystem.disableCull();
            if (blend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
            RenderSystem.depthMask(depthMask);
            RenderSystem.blendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
            RenderSystem.setShaderColor(previousColor[0], previousColor[1], previousColor[2], previousColor[3]);
            RenderSystem.setShaderTexture(0, texture0);
            RenderSystem.setShaderTexture(1, texture1);
            RenderSystem.setShader(() -> previousShader);
        }
    }

    private boolean eligible(Entity player, Camera camera, Frustum frustum) {
        return player != camera.getFocusedEntity() && player.isAlive() && !player.isSpectator()
                && (frustum == null || frustum.isVisible(player.getVisibilityBoundingBox()));
    }

    private void ensureTargets(int width, int height,int quality) {
        int divisor=Math.max(1,7-Math.max(1,Math.min(6,quality)));
        int blurWidth=Math.max(1,(width+divisor-1)/divisor),blurHeight=Math.max(1,(height+divisor-1)/divisor);
        if (mask != null && mask.textureWidth == width && mask.textureHeight == height&&blurX.textureWidth==blurWidth&&blurX.textureHeight==blurHeight) return;
        close();
        mask = framebuffer(width, height);
        blurX = framebuffer(blurWidth,blurHeight);
        blurY = framebuffer(blurX.textureWidth, blurX.textureHeight);
        outlineBuffer = new BufferAllocator(1536);
        outlines = VertexConsumerProvider.immediate(outlineBuffer);
    }

    private Framebuffer framebuffer(int width, int height) {
        Framebuffer target = new SimpleFramebuffer(width, height, false, MinecraftClient.IS_SYSTEM_MAC);
        target.setClearColor(0, 0, 0, 0);
        target.setTexFilter(GL11.GL_LINEAR);
        return target;
    }

    private void fullscreen() {
        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE);
        buffer.vertex(-1, -1, 0).texture(0, 0);
        buffer.vertex(1, -1, 0).texture(1, 0);
        buffer.vertex(1, 1, 0).texture(1, 1);
        buffer.vertex(-1, 1, 0).texture(0, 1);
        BufferRenderer.drawWithGlobalProgram(buffer.end());
    }

    @Override
    public void close() {
        if (!RenderSystem.isOnRenderThread()) {
            RenderSystem.recordRenderCall(this::close);
            return;
        }
        if (mask != null) mask.delete();
        if (blurX != null) blurX.delete();
        if (blurY != null) blurY.delete();
        if (outlineBuffer != null) outlineBuffer.close();
        mask = blurX = blurY = null;
        outlineBuffer = null;
        outlines = null;
    }

    // Glint and other layers without an outline do not contribute to the silhouette.
    private record MaskConsumer(VertexConsumer delegate) implements VertexConsumer {
        public VertexConsumer vertex(float x, float y, float z) {
            delegate.vertex(x, y, z).color(255, 255, 255, 255);
            return this;
        }
        public VertexConsumer color(int r, int g, int b, int a) { return this; }
        public VertexConsumer texture(float u, float v) { delegate.texture(u, v); return this; }
        public VertexConsumer overlay(int u, int v) { return this; }
        public VertexConsumer light(int u, int v) { return this; }
        public VertexConsumer normal(float x, float y, float z) { return this; }
    }

    private enum DiscardingConsumer implements VertexConsumer {
        INSTANCE;
        public VertexConsumer vertex(float x, float y, float z) { return this; }
        public VertexConsumer color(int r, int g, int b, int a) { return this; }
        public VertexConsumer texture(float u, float v) { return this; }
        public VertexConsumer overlay(int u, int v) { return this; }
        public VertexConsumer light(int u, int v) { return this; }
        public VertexConsumer normal(float x, float y, float z) { return this; }
    }
}
