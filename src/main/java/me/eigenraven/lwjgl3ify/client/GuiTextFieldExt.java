package me.eigenraven.lwjgl3ify.client;

import org.lwjglx.input.InputContext;

/** @see me.eigenraven.lwjgl3ify.mixins.early.game.MixinGuiTextField */
public interface GuiTextFieldExt {

    int lwjgl3ify$getCaretOffset();

    InputContext lwjgl3ify$getTextInputContext();
}
