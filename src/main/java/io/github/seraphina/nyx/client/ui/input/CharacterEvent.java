package io.github.seraphina.nyx.client.ui.input;
import net.minecraft.SharedConstants;
public record CharacterEvent(int codepoint, int modifiers) {
    public boolean isAllowedChatCharacter() { return SharedConstants.isAllowedChatCharacter((char)codepoint); }
    public String codepointAsString() { return Character.toString(codepoint); }
}
