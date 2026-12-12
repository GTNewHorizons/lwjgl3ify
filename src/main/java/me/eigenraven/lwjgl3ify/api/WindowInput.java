package me.eigenraven.lwjgl3ify.api;

import org.lwjglx.input.InputContext;
import org.lwjglx.input.Keyboard;
import org.lwjglx.input.Mouse;

/**
 * The {@link Mouse} and {@link Keyboard} input of an SDL window that a mod creates. lwjgl3ify records the input of a
 * registered window apart from the input of the display. {@code Mouse} and {@code Keyboard} report the window from
 * {@link #makeCurrent()} until {@link Restore#close()}.
 *
 * <p>
 * Call each method on the client thread.
 */
public final class WindowInput {

    private final InputContext window = new InputContext();

    /** Starts to record the input of an SDL window that the caller created and destroys. */
    public void register(long sdlWindow) {
        window.register(sdlWindow);
    }

    /** Call before {@code SDL_DestroyWindow}. */
    public void unregister() {
        window.unregister();
    }

    /** Returns the handle that makes the window before this call current again. */
    public Restore makeCurrent() {
        final InputContext previous = InputContext.current();
        window.makeCurrent();
        return previous::makeCurrent;
    }

    /** Returns whether the user asked to close this window since the last call. */
    public boolean isCloseRequested() {
        return window.isCloseRequested();
    }

    public boolean isFocused() {
        return window.hasKeyboardFocus();
    }

    /**
     * Sends the key and text events of this window since the last call to the keyboard listeners and to
     * {@code currentScreen}, while this window is current. lwjgl3ify calls the listeners for the events of the display
     * at once.
     */
    public void deliverEvents() {
        window.deliverEvents();
    }

    /** {@code try (WindowInput.Restore restore = input.makeCurrent()) { ... }} */
    public interface Restore extends AutoCloseable {

        @Override
        void close();
    }
}
