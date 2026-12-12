package org.lwjglx.input;

import static org.lwjgl.sdl.SDLMouse.*;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

import org.apache.commons.lang3.StringUtils;
import org.lwjgl.BufferUtils;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.sdl.SDL_MouseMotionEvent;
import org.lwjgl.system.MemoryStack;
import org.lwjglx.Sys;
import org.lwjglx.opengl.Display;

import me.eigenraven.lwjgl3ify.api.FloatMouseHelper;
import me.eigenraven.lwjgl3ify.client.MainThreadExec;

public class Mouse {

    // Fields for reflection compatibility with lwjgl2
    public static final int EVENT_SIZE = 1 + 1 + 4 + 4 + 4 + 8;
    private static ByteBuffer buttons = BufferUtils.createByteBuffer(32);
    private static IntBuffer coord_buffer = BufferUtils.createIntBuffer(32);
    private static ByteBuffer readBuffer = BufferUtils.createByteBuffer(32);

    private static boolean grabbed = false;

    public static volatile int sdlMouseButtonFlags = 0;

    private static boolean clipPostionToDisplay = true;

    public static int sdlToLwjglMouseButton(byte sdlMouseButton) {
        return switch (sdlMouseButton) {
            case SDL_BUTTON_LEFT -> 0;
            case SDL_BUTTON_RIGHT -> 1;
            case SDL_BUTTON_MIDDLE -> 2;
            case SDL_BUTTON_X1 -> 3;
            case SDL_BUTTON_X2 -> 4;
            default -> sdlMouseButton;
        };
    }

    public static byte lwjglToSdlMouseButton(int lwjglMouseButton) {
        return switch (lwjglMouseButton) {
            case 0 -> SDL_BUTTON_LEFT;
            case 1 -> SDL_BUTTON_RIGHT;
            case 2 -> SDL_BUTTON_MIDDLE;
            case 3 -> SDL_BUTTON_X1;
            case 4 -> SDL_BUTTON_X2;
            default -> (byte) lwjglMouseButton;
        };
    }

    public static void addMoveEvent(SDL_MouseMotionEvent event) {
        final InputContext window = InputContext.current();
        window.mouse.addMoveEvent(event, window.getPixelSize());
    }

    public static void addButtonEvent(int button, boolean pressed) {
        InputContext.current().mouse.addButtonEvent(button, pressed);
    }

    // Used for our config screen for ease of access
    public static double totalScrollAmount = 0.0;

    public static void addWheelEvent(double delta) {
        InputContext.current().mouse.addWheelEvent(delta);
    }

    public static void poll() {
        final InputContext window = InputContext.current();
        window.mouse.poll(window.getPixelSize(), window == InputContext.DISPLAY && isGrabbed());
    }

    public static void create() {
        if (currentCursor != null) {
            setNativeCursor(currentCursor);
        }
    }

    public static boolean isCreated() {
        return Display.isCreated();
    }

    public static void setGrabbed(boolean grab) {
        if (grabbed == grab) {
            return;
        }
        final MouseState display = InputContext.DISPLAY.mouse;
        MainThreadExec.runOnMainThread(() -> {
            try (final MemoryStack ms = MemoryStack.stackPush()) {
                final IntBuffer w = ms.ints(0);
                final IntBuffer h = ms.ints(0);
                SDLVideo.SDL_GetWindowSize(Display.getWindow(), w, h);
                if (!grab) {
                    SDL_WarpMouseInWindow(Display.getWindow(), w.get(0) / 2.0f, h.get(0) / 2.0f);
                }
                SDL_SetWindowRelativeMouseMode(Display.getWindow(), grab);
                if (!grab) {
                    SDL_WarpMouseInWindow(Display.getWindow(), w.get(0) / 2.0f, h.get(0) / 2.0f);
                } else if (MainThreadExec.IS_MACOS) {
                    // On macOS, grabbing the mouse again after switching away from the game can make
                    // the first mouse movement include movement caused by SDL recentering the cursor,
                    // producing an incorrect delta. SDL2 fixed the same issue by ignoring the first
                    // mouse motion event after enabling relative mouse mode, which was never ported to SDL3:
                    // https://github.com/libsdl-org/SDL/issues/7918
                    display.ignoreNextDelta = 1;
                }
                display.resetMovement();
            }
        });
        grabbed = grab;
    }

    public static boolean isGrabbed() {
        return grabbed;
    }

    public static boolean isButtonDown(int button) {
        return (InputContext.current().mouse.sdlButtonFlags & (1 << (lwjglToSdlMouseButton(button) - 1))) != 0;
    }

    public static boolean next() {
        return InputContext.current().mouse.queue.next();
    }

    public static int getEventX() {
        final MouseState mouse = InputContext.current().mouse;
        return mouse.xEvents[mouse.queue.getCurrentPos()];
    }

    public static int getEventY() {
        final MouseState mouse = InputContext.current().mouse;
        return mouse.yEvents[mouse.queue.getCurrentPos()];
    }

    public static int getEventDX() {
        final MouseState mouse = InputContext.current().mouse;
        return mouse.xEvents[mouse.queue.getCurrentPos()] - mouse.lastxEvents[mouse.queue.getCurrentPos()];
    }

    public static int getEventDY() {
        final MouseState mouse = InputContext.current().mouse;
        return mouse.yEvents[mouse.queue.getCurrentPos()] - mouse.lastyEvents[mouse.queue.getCurrentPos()];
    }

    public static long getEventNanoseconds() {
        final MouseState mouse = InputContext.current().mouse;
        return mouse.nanoTimeEvents[mouse.queue.getCurrentPos()];
    }

    public static int getEventButton() {
        final MouseState mouse = InputContext.current().mouse;
        return mouse.buttonEvents[mouse.queue.getCurrentPos()];
    }

    public static boolean getEventButtonState() {
        final MouseState mouse = InputContext.current().mouse;
        return mouse.buttonEventStates[mouse.queue.getCurrentPos()];
    }

    public static int getEventDWheel() {
        final MouseState mouse = InputContext.current().mouse;
        return mouse.wheelEvents[mouse.queue.getCurrentPos()];
    }

    public static int getX() {
        return InputContext.current().mouse.x;
    }

    public static int getY() {
        return InputContext.current().mouse.y;
    }

    public static int getDX() {
        final MouseState mouse = InputContext.current().mouse;
        int value = mouse.dx;
        mouse.dx = 0;
        mouse.dxFloat = 0;
        return value;
    }

    public static int getDY() {
        final MouseState mouse = InputContext.current().mouse;
        int value = mouse.dy;
        mouse.dy = 0;
        mouse.dyFloat = 0;
        return value;
    }

    public static float lwjgl3ify$getDXFloat() {
        final MouseState mouse = InputContext.current().mouse;
        float value = mouse.dxFloat;
        mouse.dx = 0;
        mouse.dxFloat = 0;
        return value;
    }

    public static float lwjgl3ify$getDYFloat() {
        final MouseState mouse = InputContext.current().mouse;
        float value = mouse.dyFloat;
        mouse.dy = 0;
        mouse.dyFloat = 0;
        return value;
    }

    public static void lwjgl3ify$updateMouseHelper(FloatMouseHelper mouseHelper) {
        final MouseState mouse = InputContext.current().mouse;
        mouseHelper.lwjgl3ify$setIntDX(mouse.dx);
        mouseHelper.lwjgl3ify$setIntDY(mouse.dy);
        mouseHelper.lwjgl3ify$setFloatDX(mouse.dxFloat);
        mouseHelper.lwjgl3ify$setFloatDY(mouse.dyFloat);
        mouse.dx = 0;
        mouse.dxFloat = 0;
        mouse.dy = 0;
        mouse.dyFloat = 0;
    }

    public static int getDWheel() {
        final MouseState mouse = InputContext.current().mouse;
        int value = mouse.dwheel;
        mouse.dwheel = 0;
        return value;
    }

    public static int getButtonCount() {
        return 8; // max mouse buttons supported by GLFW
    }

    public static void setClipMouseCoordinatesToWindow(boolean clip) {
        clipPostionToDisplay = clip;
    }

    public static void setCursorPosition(int new_x, int new_y) {
        if (grabbed) {
            return;
        }
        // convert back from framebuffer coordinates to screen-space coordinates
        float inv_scale = 1.0f / Display.getPixelScaleFactor();
        MainThreadExec.runOnMainThread(
            () -> { SDL_WarpMouseInWindow(Display.getWindow(), new_x * inv_scale, new_y * inv_scale); });
    }

    private static Cursor currentCursor;
    private static long systemCursor;

    public static synchronized Cursor getNativeCursor() {
        return currentCursor;
    }

    public static synchronized Cursor setNativeCursor(final Cursor cursor) {
        final Cursor prevCursor = currentCursor;
        currentCursor = cursor;
        if (!Display.isCreated()) {
            return prevCursor;
        }

        if (cursor == null) {
            if (systemCursor == 0) {
                systemCursor = Sys.checkSdl(SDL_CreateSystemCursor(SDL_SYSTEM_CURSOR_DEFAULT));
            }
            MainThreadExec.runOnMainThread(() -> SDL_SetCursor(systemCursor));
        } else {
            cursor.sdlSet();
        }

        return prevCursor;
    }

    public static void destroy() {}

    public static int getButtonIndex(String buttonName) {
        if (buttonName.matches("BUTTON[0-9]+")) {
            return Integer.parseInt(StringUtils.removeStart(buttonName, "BUTTON"));
        } else {
            return -1;
        }
    }

    public static String getButtonName(int button) {
        return "BUTTON" + button;
    }

    public static boolean hasWheel() {
        return true;
    }

    public static boolean isClipMouseCoordinatesToWindow() {
        return clipPostionToDisplay;
    }

    public static boolean isInsideWindow() {
        return Display.isVisible();
    }

    public static void updateCursor() {
        // no-op
    }
}
