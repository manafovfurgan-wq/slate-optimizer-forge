package com.slate.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.glu.GLU;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;

public class SlateRender3D {
    private static final FloatBuffer MODELVIEW = GLAllocation.createDirectFloatBuffer(16);
    private static final FloatBuffer PROJECTION = GLAllocation.createDirectFloatBuffer(16);
    private static final IntBuffer VIEWPORT = GLAllocation.createDirectIntBuffer(16);
    private static final FloatBuffer SCREEN_COORDS = GLAllocation.createDirectFloatBuffer(3);

    public static void captureMatrices() {
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MODELVIEW);
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, PROJECTION);
        GL11.glGetInteger(GL11.GL_VIEWPORT, VIEWPORT);
    }

    public static double interp(double prev, double cur, float partialTicks) {
        return prev + (cur - prev) * partialTicks;
    }

    public static AxisAlignedBB getInterpolatedBB(Minecraft mc, Entity e, float partialTicks) {
        double ix = interp(e.lastTickPosX, e.posX, partialTicks);
        double iy = interp(e.lastTickPosY, e.posY, partialTicks);
        double iz = interp(e.lastTickPosZ, e.posZ, partialTicks);
        double vx = mc.getRenderManager().viewerPosX;
        double vy = mc.getRenderManager().viewerPosY;
        double vz = mc.getRenderManager().viewerPosZ;
        AxisAlignedBB bb = e.getEntityBoundingBox();
        double dx = ix - e.posX - vx;
        double dy = iy - e.posY - vy;
        double dz = iz - e.posZ - vz;
        return new AxisAlignedBB(
                bb.minX + dx, bb.minY + dy, bb.minZ + dz,
                bb.maxX + dx, bb.maxY + dy, bb.maxZ + dz
        );
    }

    /**
     * Projects a camera-relative 3D point onto 2D scaled GUI coordinates [x, y, z]. Returns null if behind camera.
     */
    public static float[] project2D(Minecraft mc, double relX, double relY, double relZ) {
        SCREEN_COORDS.clear();
        boolean ok = GLU.gluProject((float) relX, (float) relY, (float) relZ, MODELVIEW, PROJECTION, VIEWPORT, SCREEN_COORDS);
        if (!ok) return null;
        float z = SCREEN_COORDS.get(2);
        if (z < 0.0F || z >= 1.0F) return null;
        ScaledResolution sr = new ScaledResolution(mc);
        float sf = Math.max(1, sr.getScaleFactor());
        float sx = SCREEN_COORDS.get(0) / sf;
        float sy = (mc.displayHeight - SCREEN_COORDS.get(1)) / sf;
        return new float[]{sx, sy, z};
    }

    /**
     * Projects an AxisAlignedBB (camera-relative) into 2D screen bounds [minX, minY, maxX, maxY].
     */
    public static float[] projectBox2D(Minecraft mc, AxisAlignedBB bb) {
        double[] xs = new double[]{bb.minX, bb.maxX};
        double[] ys = new double[]{bb.minY, bb.maxY};
        double[] zs = new double[]{bb.minZ, bb.maxZ};
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        boolean any = false;
        for (int ix = 0; ix < 2; ix++) {
            for (int iy = 0; iy < 2; iy++) {
                for (int iz = 0; iz < 2; iz++) {
                    float[] p = project2D(mc, xs[ix], ys[iy], zs[iz]);
                    if (p != null) {
                        any = true;
                        if (p[0] < minX) minX = p[0];
                        if (p[1] < minY) minY = p[1];
                        if (p[0] > maxX) maxX = p[0];
                        if (p[1] > maxY) maxY = p[1];
                    }
                }
            }
        }
        return any ? new float[]{minX, minY, maxX, maxY} : null;
    }

    public static void begin3D(boolean throughWalls, float lineWidth) {
        GlStateManager.pushMatrix();
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        if (throughWalls) {
            GlStateManager.disableDepth();
            GlStateManager.depthMask(false);
        }
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glLineWidth(lineWidth);
    }

    public static void end3D(boolean throughWalls) {
        GL11.glDisable(GL11.GL_LINE_SMOOTH);
        GL11.glLineWidth(1.0F);
        if (throughWalls) {
            GlStateManager.depthMask(true);
            GlStateManager.enableDepth();
        }
        GlStateManager.enableCull();
        GlStateManager.enableTexture2D();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.popMatrix();
    }

    public static void drawBoxOutline(AxisAlignedBB bb, int argb) {
        SlateRender2D.setColor(argb);
        GL11.glBegin(GL11.GL_LINES);
        // Bottom
        GL11.glVertex3d(bb.minX, bb.minY, bb.minZ); GL11.glVertex3d(bb.maxX, bb.minY, bb.minZ);
        GL11.glVertex3d(bb.maxX, bb.minY, bb.minZ); GL11.glVertex3d(bb.maxX, bb.minY, bb.maxZ);
        GL11.glVertex3d(bb.maxX, bb.minY, bb.maxZ); GL11.glVertex3d(bb.minX, bb.minY, bb.maxZ);
        GL11.glVertex3d(bb.minX, bb.minY, bb.maxZ); GL11.glVertex3d(bb.minX, bb.minY, bb.minZ);
        // Top
        GL11.glVertex3d(bb.minX, bb.maxY, bb.minZ); GL11.glVertex3d(bb.maxX, bb.maxY, bb.minZ);
        GL11.glVertex3d(bb.maxX, bb.maxY, bb.minZ); GL11.glVertex3d(bb.maxX, bb.maxY, bb.maxZ);
        GL11.glVertex3d(bb.maxX, bb.maxY, bb.maxZ); GL11.glVertex3d(bb.minX, bb.maxY, bb.maxZ);
        GL11.glVertex3d(bb.minX, bb.maxY, bb.maxZ); GL11.glVertex3d(bb.minX, bb.maxY, bb.minZ);
        // Verticals
        GL11.glVertex3d(bb.minX, bb.minY, bb.minZ); GL11.glVertex3d(bb.minX, bb.maxY, bb.minZ);
        GL11.glVertex3d(bb.maxX, bb.minY, bb.minZ); GL11.glVertex3d(bb.maxX, bb.maxY, bb.minZ);
        GL11.glVertex3d(bb.maxX, bb.minY, bb.maxZ); GL11.glVertex3d(bb.maxX, bb.maxY, bb.maxZ);
        GL11.glVertex3d(bb.minX, bb.minY, bb.maxZ); GL11.glVertex3d(bb.minX, bb.maxY, bb.maxZ);
        GL11.glEnd();
    }

    public static void drawBoxFilled(AxisAlignedBB bb, int argb) {
        SlateRender2D.setColor(argb);
        GL11.glBegin(GL11.GL_QUADS);
        // Bottom & Top
        GL11.glVertex3d(bb.minX, bb.minY, bb.minZ); GL11.glVertex3d(bb.maxX, bb.minY, bb.minZ);
        GL11.glVertex3d(bb.maxX, bb.minY, bb.maxZ); GL11.glVertex3d(bb.minX, bb.minY, bb.maxZ);
        GL11.glVertex3d(bb.minX, bb.maxY, bb.minZ); GL11.glVertex3d(bb.minX, bb.maxY, bb.maxZ);
        GL11.glVertex3d(bb.maxX, bb.maxY, bb.maxZ); GL11.glVertex3d(bb.maxX, bb.maxY, bb.minZ);
        // Sides
        GL11.glVertex3d(bb.minX, bb.minY, bb.minZ); GL11.glVertex3d(bb.minX, bb.maxY, bb.minZ);
        GL11.glVertex3d(bb.maxX, bb.maxY, bb.minZ); GL11.glVertex3d(bb.maxX, bb.minY, bb.minZ);
        GL11.glVertex3d(bb.maxX, bb.minY, bb.minZ); GL11.glVertex3d(bb.maxX, bb.maxY, bb.minZ);
        GL11.glVertex3d(bb.maxX, bb.maxY, bb.maxZ); GL11.glVertex3d(bb.maxX, bb.minY, bb.maxZ);
        GL11.glVertex3d(bb.minX, bb.minY, bb.maxZ); GL11.glVertex3d(bb.maxX, bb.minY, bb.maxZ);
        GL11.glVertex3d(bb.maxX, bb.maxY, bb.maxZ); GL11.glVertex3d(bb.minX, bb.maxY, bb.maxZ);
        GL11.glVertex3d(bb.minX, bb.minY, bb.minZ); GL11.glVertex3d(bb.minX, bb.minY, bb.maxZ);
        GL11.glVertex3d(bb.minX, bb.maxY, bb.maxZ); GL11.glVertex3d(bb.minX, bb.maxY, bb.minZ);
        GL11.glEnd();
    }

    public static void drawHorizontalSquare(double minX, double maxX, double y, double minZ, double maxZ, int argb) {
        SlateRender2D.setColor(argb);
        GL11.glBegin(GL11.GL_LINE_LOOP);
        GL11.glVertex3d(minX, y, minZ);
        GL11.glVertex3d(maxX, y, minZ);
        GL11.glVertex3d(maxX, y, maxZ);
        GL11.glVertex3d(minX, y, maxZ);
        GL11.glEnd();
    }
}
