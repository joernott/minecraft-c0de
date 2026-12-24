package de.joernott.c0de.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;
//? if >=1.21.11 {
/*import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
*///?} else {
import net.minecraft.client.renderer.RenderType;
//?}

/**
 * Where the renderers of the mod draw (task 12.1): into the buffers before 1.21.11, into the submit node collector
 * since then. The drawing code of the renderers is the same for all versions.
 */
public interface Canvas {
    /** Text in the default font, or the font of its style. */
    void text(PoseStack pose, FormattedCharSequence text, float x, float y, int color, Font.DisplayMode mode,
            int background, int light);

    /** Vertices in the given render type, positioned by the matrix of the pose. */
    void geometry(PoseStack pose, RenderType type, Geometry geometry);

    /** A rectangle behind text, at z = -0.002 in the coordinates of the pose. */
    default void textBackground(PoseStack pose, float x0, float y0, float x1, float y1, int color, int light) {
        geometry(pose, textBackground(), (last, matrix, consumer) -> {
            consumer.addVertex(matrix, x0, y0, -0.002F).setColor(color).setLight(light);
            consumer.addVertex(matrix, x0, y1, -0.002F).setColor(color).setLight(light);
            consumer.addVertex(matrix, x1, y1, -0.002F).setColor(color).setLight(light);
            consumer.addVertex(matrix, x1, y0, -0.002F).setColor(color).setLight(light);
        });
    }

    /** Draws vertices. */
    @FunctionalInterface
    interface Geometry {
        void draw(PoseStack.Pose pose, Matrix4f matrix, VertexConsumer consumer);
    }

    /** Colored quads without texture. */
    static RenderType coloredQuads() {
        //? if >=1.21.11 {
        /*return RenderTypes.debugQuads();
        *///?} else {
        return RenderType.debugQuads();
        //?}
    }

    /**
     * Colored triangles that don't write depth and are added to the colors behind them: the render type of the rays
     * of the dying ender dragon.
     */
    static RenderType overlayTriangles() {
        //? if >=1.21.11 {
        /*return RenderTypes.dragonRays();
        *///?} else {
        return RenderType.dragonRays();
        //?}
    }

    /** The backgrounds of text (before 26.3; since then the text renderer draws them). */
    static RenderType textBackground() {
        //? if >=26.3 {
        /*throw new UnsupportedOperationException("text backgrounds are submitted");
        *///?} elif >=1.21.11 {
        /*return RenderTypes.textBackground();
        *///?} else {
        return RenderType.textBackground();
        //?}
    }

    //? if >=1.21.11 {
    /*/^* The canvas of the submit node collector. ^/
    static Canvas of(net.minecraft.client.renderer.SubmitNodeCollector collector) {
        return new Canvas() {
            @Override
            public void text(PoseStack pose, FormattedCharSequence text, float x, float y, int color,
                    Font.DisplayMode mode, int background, int light) {
                collector.submitText(pose, x, y, text, false, mode, light, color, background, 0);
            }

            @Override
            public void geometry(PoseStack pose, RenderType type, Geometry geometry) {
                collector.submitCustomGeometry(
                        pose, type, (last, consumer) -> geometry.draw(last, last.pose(), consumer));
            }

            //? if >=26.3 {
            /^@Override
            public void textBackground(
                    PoseStack pose, float x0, float y0, float x1, float y1, int color, int light) {
                pose.pushPose();
                pose.translate(0, 0, -0.002F);
                collector.submitTextBackground(pose, x0, y0, x1, y1, color, Font.DisplayMode.POLYGON_OFFSET, light);
                pose.popPose();
            }
            ^///?}
        };
    }
    *///?}

    // Since 26.2, there are no buffers any more
    //? if <26.2 {
    /** The canvas of buffers. */
    static Canvas of(net.minecraft.client.renderer.MultiBufferSource buffers) {
        return new Canvas() {
            @Override
            public void text(PoseStack pose, FormattedCharSequence text, float x, float y, int color,
                    Font.DisplayMode mode, int background, int light) {
                Minecraft.getInstance().font.drawInBatch(
                        text, x, y, color, false, pose.last().pose(), buffers, mode, background, light);
            }

            @Override
            public void geometry(PoseStack pose, RenderType type, Geometry geometry) {
                geometry.draw(pose.last(), pose.last().pose(), buffers.getBuffer(type));
            }
        };
    }
    //?}
}
