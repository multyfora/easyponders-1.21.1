package net.multyfora.easyponders.ui;

import com.lowdragmc.lowdraglib2.client.utils.RenderUtils;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Scene;
import com.lowdragmc.lowdraglib2.utils.data.BlockPosFace;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.FastColor;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

final class StageOverlay {
    record Target(BlockPos pos, int color, Direction points) {
        static Target of(BlockPos pos, int color) {
            return new Target(pos, color, null);
        }

        static final Target NONE = new Target(null, 0, null);

        boolean exists() {
            return pos != null;
        }
    }

    record Region(BlockPos min, BlockPos max, BlockPos anchor) {
        static final Region NONE = new Region(BlockPos.ZERO, BlockPos.ZERO, null);

        boolean exists() {
            return anchor != null;
        }

        float[] halfExtents() {
            return new float[]{sizeX() / 2f, sizeY() / 2f, sizeZ() / 2f};
        }

        float[] centre() {
            return new float[]{min.getX() + sizeX() / 2f, min.getY() + sizeY() / 2f,
                    min.getZ() + sizeZ() / 2f};
        }

        private int sizeX() {
            return max.getX() - min.getX() + 1;
        }

        private int sizeY() {
            return max.getY() - min.getY() + 1;
        }

        private int sizeZ() {
            return max.getZ() - min.getZ() + 1;
        }
    }

    record Style(boolean marks, Predicate<BlockPos> holds, Function<BlockPosFace, Target> target,
                 Function<BlockPosFace, Region> region) {
        static final Style NONE = new Style(false, pos -> false, face -> Target.NONE, face -> Region.NONE);
    }

    private static final float HAIRLINE = 1f / 16f;
    private static final float FACE_LINE = 1f;
    private static final float FACE_INSET = 0.5f;

    private static final float HOVER_FILL = 0.07f;
    private static final float HOVER_EDGE = 0.55f;
    private static final float PICKED_FILL = 0.13f;
    private static final float PICKED_EDGE = 0.95f;
    private static final float GHOST_FILL = 0.20f;
    private static final float GHOST_EDGE = 0.85f;
    private static final float GHOST_POINT_FILL = 0.26f;
    private static final float GHOST_POINT_EDGE = 0.9f;

    private final Scene scene;
    private Supplier<Style> style = () -> Style.NONE;

    StageOverlay(Scene scene) {
        this.scene = scene;
    }

    StageOverlay style(Supplier<Style> style) {
        this.style = style;
        return this;
    }

    void attach() {
        scene.setRenderFacing(false);
        scene.setRenderSelect(false);
        scene.setAfterWorldRender(after -> draw());
    }

    void draw() {
        boolean culling = org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_CULL_FACE);
        RenderSystem.disableCull();
        try {
            drawOverlay();
        } finally {
            if (culling) {
                RenderSystem.enableCull();
            }
        }
    }

    private void drawOverlay() {
        Style style = this.style.get();
        var hovering = scene.isDragging() ? scene.getLastClickPosFace() : scene.getLastHoverPosFace();
        var picked = scene.getLastSelectedPosFace();

        Region region = style.region().apply(hovering);
        if (region.exists()) {
            RenderSystem.disableDepthTest();
            regionMark(region);
            faceMark(region.anchor(), Direction.UP, GHOST_POINT_FILL, GHOST_POINT_EDGE);
            RenderSystem.enableDepthTest();
        }

        if (!style.marks()) {
            return;
        }
        if (picked != null && !style.holds().test(picked.pos())) {
            picked = null;
        }
        if (hovering == null && picked == null) {
            return;
        }

        Target ghost = hovering == null ? Target.NONE : style.target().apply(hovering);
        RenderSystem.enableDepthTest();
        if (ghost.exists()) {
            ghostFill(ghost);
        }
        RenderSystem.disableDepthTest();
        if (ghost.exists()) {
            ghostEdges(ghost);
            if (ghost.points() != null) {
                faceMark(ghost.pos(), ghost.points(), GHOST_POINT_FILL, GHOST_POINT_EDGE);
            }
        }
        if (hovering != null) {
            faceMark(hovering.pos(), hovering.facing(), HOVER_FILL, HOVER_EDGE);
        }
        if (picked != null) {
            faceMark(picked.pos(), picked.facing(), PICKED_FILL, PICKED_EDGE);
        }
        RenderSystem.enableDepthTest();
    }

    private static void faceMark(BlockPos pos, Direction face, float fill, float edge) {
        var pose = new PoseStack();
        RenderUtils.moveToFace(pose, pos.getX(), pos.getY(), pos.getZ(), face);
        RenderUtils.rotateToFace(pose, face, null);
        pose.scale(1f / 16f, 1f / 16f, 0f);
        pose.translate(-8f, -8f, 0f);
        Matrix4f mat = pose.last().pose();

        float lo = FACE_INSET;
        float hi = 16f - FACE_INSET;
        var buffer = begin();
        if (fill > 0f) {
            quad(buffer, mat, lo, lo, hi, hi, Theme.ACCENT, fill);
        }
        ring(buffer, mat, lo, hi, Theme.ACCENT, edge);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }

    private static void ghostFill(Target ghost) {
        var pose = atBlock(ghost.pos());
        var buffer = begin();
        RenderUtils.renderCubeFace(pose, buffer,
                -0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f,
                red(ghost.color()), green(ghost.color()), blue(ghost.color()), GHOST_FILL);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }

    record Edge(int axis, int signU, int signV) {
    }

    static List<Edge> cubeEdges() {
        List<Edge> edges = new ArrayList<>(12);
        for (int axis = 0; axis < 3; axis++) {
            for (int signU : new int[]{-1, 1}) {
                for (int signV : new int[]{-1, 1}) {
                    edges.add(new Edge(axis, signU, signV));
                }
            }
        }
        return edges;
    }

    static float[] edgeSpan(float half, float thickness, int sign) {
        return sign > 0
                ? new float[]{half, half + thickness}
                : new float[]{-half - thickness, -half};
    }

    private static void ghostEdges(Target ghost) {
        boxEdges(atBlock(ghost.pos()).last().pose(), new float[]{0.5f, 0.5f, 0.5f}, ghost.color());
    }

    private static void boxEdges(Matrix4f mat, float[] half, int color) {
        float[] corner = new float[3];
        var buffer = begin();
        for (Edge edge : cubeEdges()) {
            int u = (edge.axis() + 1) % 3;
            int v = (edge.axis() + 2) % 3;
            float span = half[edge.axis()];
            float[] us = edgeSpan(span, HAIRLINE, edge.signU());
            float[] vs = edgeSpan(span, HAIRLINE, edge.signV());
            cap(buffer, mat, corner, u, us, v, vs, edge.axis(), -span, color);
            cap(buffer, mat, corner, u, us, v, vs, edge.axis(), span, color);
        }
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }

    private static void regionMark(Region region) {
        float[] half = region.halfExtents();
        float[] centre = region.centre();
        var pose = new PoseStack();
        pose.translate(centre[0], centre[1], centre[2]);
        var buffer = begin();
        RenderUtils.renderCubeFace(pose, buffer,
                -half[0], -half[1], -half[2], half[0], half[1], half[2],
                red(Theme.ACCENT), green(Theme.ACCENT), blue(Theme.ACCENT), GHOST_FILL);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        boxEdges(pose.last().pose(), half, Theme.ACCENT);
    }

    private static void cap(BufferBuilder buffer, Matrix4f mat, float[] corner, int u, float[] us,
                            int v, float[] vs, int axis, float at, int color) {
        vertex(buffer, mat, corner, axis, at, u, us[0], v, vs[0], color);
        vertex(buffer, mat, corner, axis, at, u, us[1], v, vs[0], color);
        vertex(buffer, mat, corner, axis, at, u, us[1], v, vs[1], color);
        vertex(buffer, mat, corner, axis, at, u, us[0], v, vs[1], color);
    }

    private static void vertex(BufferBuilder buffer, Matrix4f mat, float[] p,
                               int axis, float at, int u, float uv, int v, float vv, int color) {
        p[axis] = at;
        p[u] = uv;
        p[v] = vv;
        buffer.addVertex(mat, p[0], p[1], p[2]).setColor(red(color), green(color), blue(color), GHOST_EDGE);
    }

    private static void ring(BufferBuilder buffer, Matrix4f mat, float lo, float hi, int color, float alpha) {
        quad(buffer, mat, lo, lo, hi, lo + FACE_LINE, color, alpha);
        quad(buffer, mat, lo, hi - FACE_LINE, hi, hi, color, alpha);
        quad(buffer, mat, lo, lo + FACE_LINE, lo + FACE_LINE, hi - FACE_LINE, color, alpha);
        quad(buffer, mat, hi - FACE_LINE, lo + FACE_LINE, hi, hi - FACE_LINE, color, alpha);
    }

    private static void quad(BufferBuilder buffer, Matrix4f mat, float x0, float y0, float x1, float y1,
                             int color, float alpha) {
        flat(buffer, mat, x0, y0, color, alpha);
        flat(buffer, mat, x1, y0, color, alpha);
        flat(buffer, mat, x1, y1, color, alpha);
        flat(buffer, mat, x0, y1, color, alpha);
    }

    private static void flat(BufferBuilder buffer, Matrix4f mat, float x, float y, int color, float alpha) {
        buffer.addVertex(mat, x, y, 0f).setColor(red(color), green(color), blue(color), alpha);
    }

    private static BufferBuilder begin() {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        return Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
    }

    private static PoseStack atBlock(BlockPos pos) {
        var pose = new PoseStack();
        pose.translate(pos.getX() + 0.5f, pos.getY() + 0.5f, pos.getZ() + 0.5f);
        return pose;
    }

    private static float red(int color) {
        return FastColor.ARGB32.red(color) / 255f;
    }

    private static float green(int color) {
        return FastColor.ARGB32.green(color) / 255f;
    }

    private static float blue(int color) {
        return FastColor.ARGB32.blue(color) / 255f;
    }
}
