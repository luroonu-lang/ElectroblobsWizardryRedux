package com.binaris.wizardry.client.renderer;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.jetbrains.annotations.NotNull;

/// Wraps a [MultiBufferSource] so every vertex written through it has its color multiplied by a fixed tint. Used to
/// tint and fade out spectral summons (spirit wolf, spirit horse...) without touching their models: the wrapped entity
/// must be drawn with a translucent render type for the alpha to show.
public final class FadingBufferSource {

    private FadingBufferSource() {
    }

    /// @return the given buffer source if `alpha >= 1`, otherwise a wrapper that scales the alpha of each vertex.
    public static MultiBufferSource wrap(MultiBufferSource source, float alpha) {
        if (alpha >= 1) return source;
        return wrap(source, 1, 1, 1, alpha);
    }

    /// @return a wrapper that multiplies the color of each vertex by the given factors (each between 0 and 1).
    public static MultiBufferSource wrap(MultiBufferSource source, float red, float green, float blue, float alpha) {
        float a = Math.max(0, Math.min(alpha, 1));
        return type -> new FadingVertexConsumer(source.getBuffer(type), red, green, blue, a);
    }

    private record FadingVertexConsumer(VertexConsumer delegate, float red, float green, float blue,
                                        float alpha) implements VertexConsumer {
        @Override
        public @NotNull VertexConsumer vertex(double x, double y, double z) {
            delegate.vertex(x, y, z);
            return this;
        }

        @Override
        public @NotNull VertexConsumer color(int r, int g, int b, int a) {
            delegate.color((int) (r * red), (int) (g * green), (int) (b * blue), (int) (a * alpha));
            return this;
        }

        @Override
        public @NotNull VertexConsumer uv(float u, float v) {
            delegate.uv(u, v);
            return this;
        }

        @Override
        public @NotNull VertexConsumer overlayCoords(int u, int v) {
            delegate.overlayCoords(u, v);
            return this;
        }

        @Override
        public @NotNull VertexConsumer uv2(int u, int v) {
            delegate.uv2(u, v);
            return this;
        }

        @Override
        public @NotNull VertexConsumer normal(float x, float y, float z) {
            delegate.normal(x, y, z);
            return this;
        }

        @Override
        public void endVertex() {
            delegate.endVertex();
        }

        @Override
        public void defaultColor(int r, int g, int b, int a) {
            delegate.defaultColor((int) (r * red), (int) (g * green), (int) (b * blue), (int) (a * alpha));
        }

        @Override
        public void unsetDefaultColor() {
            delegate.unsetDefaultColor();
        }
    }
}
