package com.example.flatbedrock;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Matrix4f;

import java.util.List;

public final class EspRenderer {
    private EspRenderer() {
    }

    public static void render(WorldRenderContext ctx) {
        EspConfig cfg = EspConfig.INSTANCE;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!cfg.enabled || mc.world == null || mc.player == null) return;
        if (mc.world.getRegistryKey() != World.OVERWORLD) return;

        MatrixStack matrices = ctx.matrixStack();
        if (matrices == null) return;

        FormationManager mgr = FlatBedrockEspClient.MANAGER;
        int pcx = mc.player.getBlockX() >> 4;
        int pcz = mc.player.getBlockZ() >> 4;
        int r = cfg.chunkRadius;

        Vec3d cam = ctx.camera().getPos();
        Matrix4f mat = matrices.peek().getPositionMatrix();

        BufferBuilder buf = null;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                List<Formation> list = mgr.get(pcx + dx, pcz + dz);
                if (list == null || list.isEmpty()) continue;
                for (Formation f : list) {
                    if (buf == null) {
                        buf = Tessellator.getInstance().begin(VertexFormat.DrawMode.LINES, VertexFormats.LINES);
                    }
                    int rgb = f.length() == 3 ? cfg.color1x3 : cfg.color1x4;
                    float cr = ((rgb >> 16) & 0xFF) / 255f;
                    float cg = ((rgb >> 8) & 0xFF) / 255f;
                    float cb = (rgb & 0xFF) / 255f;
                    drawBox(buf, mat, f.box().expand(0.003), cam, cr, cg, cb, cfg.alpha);
                }
            }
        }
        if (buf == null) return;
        BuiltBuffer built = buf.endNullable();
        if (built == null) return;

        RenderSystem.setShader(ShaderProgramKeys.RENDERTYPE_LINES);
        RenderSystem.lineWidth(cfg.lineWidth);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        if (cfg.seeThroughBlocks) RenderSystem.disableDepthTest();
        else RenderSystem.enableDepthTest();

        BufferRenderer.drawWithGlobalProgram(built);

        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.lineWidth(1.0f);
        RenderSystem.disableBlend();
    }

    private static void drawBox(BufferBuilder b, Matrix4f m, Box box, Vec3d cam,
                                float r, float g, float bl, float a) {
        float x1 = (float) (box.minX - cam.x), y1 = (float) (box.minY - cam.y), z1 = (float) (box.minZ - cam.z);
        float x2 = (float) (box.maxX - cam.x), y2 = (float) (box.maxY - cam.y), z2 = (float) (box.maxZ - cam.z);

        line(b, m, x1, y1, z1, x2, y1, z1, r, g, bl, a);
        line(b, m, x2, y1, z1, x2, y1, z2, r, g, bl, a);
        line(b, m, x2, y1, z2, x1, y1, z2, r, g, bl, a);
        line(b, m, x1, y1, z2, x1, y1, z1, r, g, bl, a);
        line(b, m, x1, y2, z1, x2, y2, z1, r, g, bl, a);
        line(b, m, x2, y2, z1, x2, y2, z2, r, g, bl, a);
        line(b, m, x2, y2, z2, x1, y2, z2, r, g, bl, a);
        line(b, m, x1, y2, z2, x1, y2, z1, r, g, bl, a);
        line(b, m, x1, y1, z1, x1, y2, z1, r, g, bl, a);
        line(b, m, x2, y1, z1, x2, y2, z1, r, g, bl, a);
        line(b, m, x2, y1, z2, x2, y2, z2, r, g, bl, a);
        line(b, m, x1, y1, z2, x1, y2, z2, r, g, bl, a);
    }

    private static void line(BufferBuilder b, Matrix4f m,
                             float x1, float y1, float z1, float x2, float y2, float z2,
                             float r, float g, float bl, float a) {
        float dx = x2 - x1, dy = y2 - y1, dz = z2 - z1;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len == 0) return;
        dx /= len;
        dy /= len;
        dz /= len;
        b.vertex(m, x1, y1, z1).color(r, g, bl, a).normal(dx, dy, dz);
        b.vertex(m, x2, y2, z2).color(r, g, bl, a).normal(dx, dy, dz);
    }
}
