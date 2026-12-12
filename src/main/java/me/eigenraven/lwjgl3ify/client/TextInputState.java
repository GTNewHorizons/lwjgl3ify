package me.eigenraven.lwjgl3ify.client;

import java.lang.ref.WeakReference;

import net.minecraft.client.gui.GuiTextField;

import org.jetbrains.annotations.ApiStatus;
import org.lwjglx.input.InputContext;

/**
 * Each window has one {@code TextInputState}. {@link TextFieldHandler} changes the state of
 * {@link InputContext#current()}.
 */
@ApiStatus.Internal
public final class TextInputState {

    static final WeakReference<GuiTextField> NULL_TEXT_FIELD = new WeakReference<>(null);

    int textInputDepth = 0;
    WeakReference<GuiTextField> focusedTextInput = NULL_TEXT_FIELD;
    final StringBuilder textBuffer = new StringBuilder(8);
    final int[] lastTextInputArea = new int[5];
    boolean textInputAreaSent = false;
    boolean textInputAreaSet = false;
}
