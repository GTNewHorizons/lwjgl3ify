package org.lwjglx.input;

import org.jetbrains.annotations.ApiStatus;

import com.github.bsideup.jabel.Desugar;

/** {@code scale} is the number of framebuffer pixels per screen coordinate of the SDL window. */
@ApiStatus.Internal
@Desugar
public record PixelSize(int width, int height, float scale) {}
