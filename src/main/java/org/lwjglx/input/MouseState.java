package org.lwjglx.input;

import org.jetbrains.annotations.ApiStatus;
import org.lwjgl.sdl.SDL_MouseMotionEvent;
import org.lwjglx.Sys;

import me.eigenraven.lwjgl3ify.core.Config;

/** Each window has one {@code MouseState}. {@link Mouse} reads the state of {@link InputContext#current()}. */
@ApiStatus.Internal
public final class MouseState {

    int lastEventX = 0;
    int lastEventY = 0;

    int latestX = 0;
    int latestY = 0;

    int x = 0;
    int y = 0;

    int dx = 0, dy = 0, dwheel = 0;
    float dxFloat = 0, dyFloat = 0;

    // Accumulate small floating-point movements
    float dxAccum = 0.0f, dyAccum = 0.0f;

    double fractionalWheelPosition = 0.0;

    volatile int sdlButtonFlags = 0;

    int ignoreNextDelta = 0;
    private int ignoreNextMove = 0;

    final EventQueue queue = new EventQueue(128);

    final int[] buttonEvents = new int[queue.getMaxEvents()];
    final boolean[] buttonEventStates = new boolean[queue.getMaxEvents()];
    final int[] xEvents = new int[queue.getMaxEvents()];
    final int[] yEvents = new int[queue.getMaxEvents()];
    final int[] wheelEvents = new int[queue.getMaxEvents()];
    final int[] lastxEvents = new int[queue.getMaxEvents()];
    final int[] lastyEvents = new int[queue.getMaxEvents()];
    final long[] nanoTimeEvents = new long[queue.getMaxEvents()];

    public void addMoveEvent(SDL_MouseMotionEvent event, PixelSize pixelSize) {
        if (ignoreNextMove > 0) {
            ignoreNextMove--;
            return;
        }
        final float scale = pixelSize.scale();
        final float mouseX = event.x() * scale;
        final float mouseY = event.y() * scale;
        // convert from screen-space coordinates to framebuffer coordinates
        dxFloat += event.xrel() * scale;
        dyFloat -= event.yrel() * scale;
        dxAccum += event.xrel() * scale;
        dyAccum -= event.yrel() * scale;
        final int wholeDx = Math.round(dxAccum), wholeDy = Math.round(dyAccum);
        dxAccum -= wholeDx;
        dyAccum -= wholeDy;
        dx += wholeDx;
        dy += wholeDy;
        latestX = (int) mouseX;
        latestY = pixelSize.height() - (int) mouseY;
        if (ignoreNextDelta > 0) {
            ignoreNextDelta--;
            x = latestX;
            y = latestY;
            lastEventX = latestX;
            lastEventY = latestY;
            resetMovement();
        }

        // Coalesce with the last unread motion event, so a burst of motion can't evict button events from the queue
        if (queue.getEventCount() > 0) {
            final int last = queue.getLastWrittenPos();
            if (buttonEvents[last] == -1 && wheelEvents[last] == 0) {
                lastEventX = latestX;
                lastEventY = latestY;
                xEvents[last] = latestX;
                yEvents[last] = latestY;
                nanoTimeEvents[last] = Sys.getNanoTime();
                return;
            }
        }

        addEvent(-1, false, 0);
    }

    public void addButtonEvent(int button, boolean pressed) {
        addEvent(button, pressed, 0);
    }

    public void addWheelEvent(double delta) {
        if (Config.INPUT_INVERT_WHEEL) {
            delta = -delta;
        }
        delta *= Config.INPUT_SCROLL_SPEED;
        if (Config.FORCE_DISCRETE_SCROLLING) {
            delta = Math.signum(delta);
        }

        // Round instead of truncating toward zero, otherwise the first notch after a direction change is lost when
        // hi-res sub-steps don't sum to exactly one notch (e.g. Logitech MagSpeed wheels)
        final int lastWheel = (int) Math.round(fractionalWheelPosition);
        fractionalWheelPosition += delta;
        Mouse.totalScrollAmount += delta;
        final int newWheel = (int) Math.round(fractionalWheelPosition);
        if (newWheel != lastWheel) {
            dwheel += newWheel - lastWheel;
            addEvent(-1, false, newWheel - lastWheel);
        }
        fractionalWheelPosition -= newWheel;
    }

    private void addEvent(int button, boolean pressed, int wheel) {
        final int pos = queue.getNextPos();
        lastxEvents[pos] = lastEventX;
        lastyEvents[pos] = lastEventY;
        lastEventX = latestX;
        lastEventY = latestY;

        xEvents[pos] = latestX;
        yEvents[pos] = latestY;
        wheelEvents[pos] = wheel;
        buttonEvents[pos] = button;
        buttonEventStates[pos] = pressed;
        nanoTimeEvents[pos] = Sys.getNanoTime();

        queue.add();
    }

    void poll(int sdlButtonFlags, PixelSize pixelSize, boolean isGrabbed) {
        this.sdlButtonFlags = sdlButtonFlags;
        poll(pixelSize, isGrabbed);
    }

    void poll(PixelSize pixelSize, boolean isGrabbed) {
        if (!isGrabbed && Mouse.isClipMouseCoordinatesToWindow()) {
            latestX = Math.max(0, Math.min(latestX, pixelSize.width() - 1));
            latestY = Math.max(0, Math.min(latestY, pixelSize.height() - 1));
        }

        x = latestX;
        y = latestY;
    }

    void resetMovement() {
        dx = 0;
        dy = 0;
        dxAccum = 0;
        dyAccum = 0;
        dxFloat = 0;
        dyFloat = 0;
    }
}
