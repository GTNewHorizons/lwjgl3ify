package org.lwjglx.input;

import java.awt.event.KeyEvent;
import java.util.Queue;
import java.util.concurrent.ArrayBlockingQueue;

import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;
import org.lwjglx.Sys;

import me.eigenraven.lwjgl3ify.Lwjgl3ify;
import me.eigenraven.lwjgl3ify.api.InputEvents;
import me.eigenraven.lwjgl3ify.core.Config;

/**
 * Each window has one {@code KeyboardState}. The queue of {@link InputContext#current()} is
 * {@link Keyboard#eventQueue}, because mods read and replace that field.
 */
@ApiStatus.Internal
public final class KeyboardState {

    // the SDL main thread can add a key event while the client thread switches windows
    private static final Object QUEUE_LOCK = new Object();

    /** The queue of this window while another window is current, or null while this window is current. */
    private @Nullable Queue<Keyboard.KeyEvent> storedQueue;
    boolean doRepeatEvents = false;

    public KeyboardState(boolean initiallyCurrent) {
        if (!initiallyCurrent) {
            storedQueue = new ArrayBlockingQueue<>(256);
            // the head of the queue is the event that Keyboard.getEventKey() and the other getters read
            storedQueue.add(new Keyboard.KeyEvent(0, 0, '\0', Keyboard.KeyState.RELEASE, Sys.getNanoTime()));
        }
    }

    public void makeCurrent(KeyboardState previous) {
        synchronized (QUEUE_LOCK) {
            previous.storedQueue = Keyboard.eventQueue;
            Keyboard.eventQueue = storedQueue;
            storedQueue = null;
        }
    }

    public void addSdlKeyEvent(int key, int scancode, InputEvents.KeyAction action, int c, long nanoTime) {
        final Keyboard.KeyState state = switch (action) {
            case PRESSED -> Keyboard.KeyState.PRESS;
            case RELEASED -> Keyboard.KeyState.RELEASE;
            case REPEATED -> Keyboard.KeyState.REPEAT;
        };
        addRawKeyEvent(
            new Keyboard.KeyEvent(
                KeyCodes.sdlScancodeToLwjgl(scancode),
                KeyCodes.sdlKeycodeToLwjgl(key),
                c,
                state,
                nanoTime));
    }

    public void addRawKeyEvent(Keyboard.KeyEvent event) {
        final boolean actuallyDoRepeatEvents = doRepeatEvents || Config.INPUT_ALWAYS_REPEAT_KEYS;
        if (event == null || (event.state == Keyboard.KeyState.REPEAT && !actuallyDoRepeatEvents)) {
            return;
        }
        if (Config.DEBUG_PRINT_KEY_EVENTS) {
            Lwjgl3ify.LOG.info(
                "[DEBUG-KEY-QUEUE] queued key event key:{} action:{} state:{} charname:{} naive-char:{}",
                event.key,
                event.state,
                event.state,
                KeyEvent.getKeyText(KeyCodes.lwjglToAwt(event.key)),
                (event.key >= 32 && event.key < 127) ? (event.key) : '?');
        }
        addEvent(event);
    }

    public void addCharEvent(int c) {
        if (Config.DEBUG_PRINT_KEY_EVENTS) {
            Lwjgl3ify.LOG.info("[DEBUG-KEY-QUEUE] queued char virtual keypress codepoint:{} char:{}", c, c);
        }
        addEvent(
            new Keyboard.KeyEvent(Keyboard.KEY_NONE, Keyboard.KEY_NONE, c, Keyboard.KeyState.PRESS, Sys.getNanoTime()));
    }

    private void addEvent(Keyboard.KeyEvent event) {
        synchronized (QUEUE_LOCK) {
            final Queue<Keyboard.KeyEvent> queue = storedQueue != null ? storedQueue : Keyboard.eventQueue;
            try {
                queue.add(event);
            } catch (IllegalStateException ignored) {}
        }
    }
}
