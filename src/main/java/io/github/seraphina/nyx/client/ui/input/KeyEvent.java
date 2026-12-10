package io.github.seraphina.nyx.client.ui.input;
import net.minecraft.client.gui.screens.Screen;
public record KeyEvent(int key, int scancode, int modifiers) {
    public boolean isEscape() { return key == 256; }
    public boolean isSelection() { return key == 257 || key == 335 || key == 32; }
    public boolean isLeft() { return key == 263; }
    public boolean isRight() { return key == 262; }
    public boolean isSelectAll() { return Screen.isSelectAll(key); }
    public boolean isCopy() { return Screen.isCopy(key); }
    public boolean isCut() { return Screen.isCut(key); }
    public boolean isPaste() { return Screen.isPaste(key); }
}
