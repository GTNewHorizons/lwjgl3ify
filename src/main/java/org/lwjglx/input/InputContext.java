package org.lwjglx.input;

import static org.lwjgl.sdl.SDLEvents.*;
import static org.lwjgl.sdl.SDLVideo.*;

import java.nio.IntBuffer;
import java.util.Collection;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.sdl.SDL_WindowEvent;
import org.lwjgl.system.MemoryStack;
import org.lwjglx.Lwjgl3ifyEventLoop;

import me.eigenraven.lwjgl3ify.client.MainThreadExec;
import me.eigenraven.lwjgl3ify.client.TextInputState;

/**
 * The display and each SDL window that a mod registers have one {@code InputContext}. {@link Mouse} and
 * {@link Keyboard} report {@link #current()}. {@link Lwjgl3ifyEventLoop} writes each input event to the window of the
 * event, and skips the input of unregistered windows.
 */
@ApiStatus.Internal
public final class InputContext {

    public static final InputContext DISPLAY = new InputContext(true);
    private static final Map<Integer, InputContext> REGISTERED = new ConcurrentHashMap<>();
    private static volatile InputContext current = DISPLAY;
    private static volatile InputContext keyboardFocus = DISPLAY;

    public final MouseState mouse = new MouseState();
    public final KeyboardState keyboard;
    public final TextInputState textInput = new TextInputState();
    private final Queue<Runnable> pendingListenerEvents = new ConcurrentLinkedQueue<>();

    public InputContext() {
        this(false);
    }

    private InputContext(boolean initiallyCurrent) {
        keyboard = new KeyboardState(initiallyCurrent);
    }

    private volatile long sdlWindow;
    private volatile int windowId;
    private volatile PixelSize pixelSize = new PixelSize(1, 1, 1.0f);
    private volatile boolean isCloseRequested = false;

    public static InputContext current() {
        return current;
    }

    public void register(long sdlWindow) {
        MainThreadExec.runOnMainThread(() -> {
            attach(sdlWindow);
            REGISTERED.put(windowId, this);
            if ((SDL_GetWindowFlags(sdlWindow) & SDL_WINDOW_INPUT_FOCUS) != 0) {
                keyboardFocus = this;
            }
        });
    }

    /** Call on the main thread. */
    public void attach(long sdlWindow) {
        this.sdlWindow = sdlWindow;
        windowId = SDL_GetWindowID(sdlWindow);
        readPixelSize();
    }

    private void readPixelSize() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            final IntBuffer width = stack.ints(0);
            final IntBuffer height = stack.ints(0);
            SDL_GetWindowSizeInPixels(sdlWindow, width, height);
            final float scale = SDL_GetWindowPixelDensity(sdlWindow);
            pixelSize = new PixelSize(Math.max(1, width.get(0)), Math.max(1, height.get(0)), scale);
        }
    }

    public void unregister() {
        REGISTERED.remove(windowId);
        if (keyboardFocus == this) {
            keyboardFocus = DISPLAY;
        }
        if (current == this) {
            DISPLAY.makeCurrent();
        }
    }

    public void makeCurrent() {
        final InputContext previous = current;
        if (previous == this) {
            return;
        }
        keyboard.makeCurrent(previous.keyboard);
        current = this;
    }

    public boolean isCloseRequested() {
        final boolean wasRequested = isCloseRequested;
        isCloseRequested = false;
        return wasRequested;
    }

    public boolean hasKeyboardFocus() {
        return keyboardFocus == this;
    }

    public void deliverEvents() {
        runAsCurrent(() -> {
            for (Runnable event = pendingListenerEvents.poll(); event != null; event = pendingListenerEvents.poll()) {
                event.run();
            }
        });
    }

    private void runAsCurrent(Runnable events) {
        final InputContext previous = current;
        makeCurrent();
        try {
            events.run();
        } finally {
            previous.makeCurrent();
        }
    }

    /** Sends a key or text event of the display to the keyboard listeners, and queues the event of another window. */
    public void sendToListeners(Runnable event) {
        if (this == DISPLAY) {
            runAsCurrent(event);
            return;
        }
        pendingListenerEvents.add(event);
    }

    public long getSdlWindow() {
        return sdlWindow;
    }

    public PixelSize getPixelSize() {
        return pixelSize;
    }

    /**
     * Call on the main thread.
     *
     * @return whether the event belongs to a registered window
     */
    public static boolean handleWindowEvent(SDL_WindowEvent event) {
        final InputContext window = findWindow(event.windowID());
        if (window == null) {
            return false;
        }
        final int type = event.type();
        if (type == SDL_EVENT_WINDOW_PIXEL_SIZE_CHANGED || type == SDL_EVENT_WINDOW_DISPLAY_SCALE_CHANGED) {
            window.readPixelSize();
        }
        if (window == DISPLAY) {
            return false;
        }

        switch (type) {
            case SDL_EVENT_WINDOW_FOCUS_GAINED -> keyboardFocus = window;
            case SDL_EVENT_WINDOW_FOCUS_LOST -> {
                if (keyboardFocus == window) {
                    keyboardFocus = DISPLAY;
                }
            }
            case SDL_EVENT_WINDOW_CLOSE_REQUESTED -> window.isCloseRequested = true;
            default -> {}
        }
        return true;
    }

    /** Returns the display for window ID 0. */
    public static @Nullable InputContext findWindow(int windowId) {
        if (windowId == 0 || windowId == DISPLAY.windowId) {
            return DISPLAY;
        }
        return REGISTERED.get(windowId);
    }

    public static Collection<InputContext> getRegistered() {
        return REGISTERED.values();
    }

    /**
     * Polls the pointer of each window. Only the window under the pointer has SDL button flags. The display has the
     * flags while the pointer is over an unregistered window.
     */
    public static void pollPointers(int sdlButtonFlags, int mouseFocusWindowId) {
        final InputContext hovered = findWindow(mouseFocusWindowId);
        final int displayButtonFlags = hovered == null || hovered == DISPLAY ? sdlButtonFlags : 0;
        Mouse.sdlMouseButtonFlags = displayButtonFlags;
        DISPLAY.mouse.poll(displayButtonFlags, DISPLAY.pixelSize, Mouse.isGrabbed());
        for (InputContext window : REGISTERED.values()) {
            window.mouse.poll(window == hovered ? sdlButtonFlags : 0, window.pixelSize, false);
        }
    }
}
