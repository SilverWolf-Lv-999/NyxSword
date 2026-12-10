package io.github.seraphina.nyx.client.ui.input;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
public abstract class InputScreen extends Screen {
    protected InputScreen(Component title) { super(title); }
    @Override
    public final boolean mouseClicked(double x, double y, int button) { return mouseClicked(new MouseButtonEvent(x,y,button), false); }
    @Override
    public final boolean mouseReleased(double x, double y, int button) { return mouseReleased(new MouseButtonEvent(x,y,button)); }
    @Override
    public final boolean mouseDragged(double x, double y, int button, double dx, double dy) { return mouseDragged(new MouseButtonEvent(x,y,button),dx,dy); }
    @Override
    public final boolean mouseScrolled(double x, double y, double delta) { return mouseScrolled(x,y,0,delta); }
    @Override
    public final boolean keyPressed(int key,int scanCode,int modifiers) { return keyPressed(new KeyEvent(key,scanCode,modifiers)); }
    @Override
    public final boolean charTyped(char character,int modifiers) { return charTyped(new CharacterEvent(character,modifiers)); }
    public void renderBackground(net.minecraft.client.gui.GuiGraphics graphics, int mouseX, int mouseY, float partialTick) { super.renderBackground(graphics); }
    protected void renderBlurredBackground(net.minecraft.client.gui.GuiGraphics graphics) { super.renderBackground(graphics); }
    public boolean mouseClicked(MouseButtonEvent e,boolean doubleClick) { return super.mouseClicked(e.x(),e.y(),e.button()); }
    public boolean mouseReleased(MouseButtonEvent e) { return super.mouseReleased(e.x(),e.y(),e.button()); }
    public boolean mouseDragged(MouseButtonEvent e,double dx,double dy) { return super.mouseDragged(e.x(),e.y(),e.button(),dx,dy); }
    public boolean mouseScrolled(double x,double y,double dx,double dy) { return super.mouseScrolled(x,y,dy); }
    public boolean keyPressed(KeyEvent e) { return super.keyPressed(e.key(),e.scancode(),e.modifiers()); }
    public boolean charTyped(CharacterEvent e) { return super.charTyped((char)e.codepoint(),e.modifiers()); }
}
