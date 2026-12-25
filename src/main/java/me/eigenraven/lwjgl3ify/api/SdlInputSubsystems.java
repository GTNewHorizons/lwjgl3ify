package me.eigenraven.lwjgl3ify.api;

import me.eigenraven.lwjgl3ify.rfb.EarlyConfig;

/**
 * Lets mods turn on SDL's joystick, gamepad, haptic and sensor support, which lwjgl3ify leaves off by default.
 */
public final class SdlInputSubsystems {

    private SdlInputSubsystems() {}

    /**
     * Callable from RFB plugins and mods. The subsystems start with SDL, or on the next {@code Display.update()} if
     * it is already running. They can fail to start, so check {@code SDL_WasInit} first.
     */
    public static void request() {
        EarlyConfig.SDL_INPUT_REQUESTED = true;
    }
}
