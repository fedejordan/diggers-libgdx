package com.mhatxotic.diggers.input;

/** Keyboard event callback. Screens implement this to handle key input. */
public interface KeyHandler {
    void onKeyDown(int keycode);
    void onKeyUp(int keycode);
}
