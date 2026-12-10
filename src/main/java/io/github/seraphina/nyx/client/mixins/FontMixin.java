package io.github.seraphina.nyx.client.mixins;
import io.github.seraphina.nyx.client.module.client.NameProtection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
@Mixin(Font.class)
public class FontMixin {
    @ModifyVariable(method = {"drawInBatch(Ljava/lang/String;FFIZLorg/joml/Matrix4f;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/gui/Font$DisplayMode;IIZ)I", "width(Ljava/lang/String;)I", "plainSubstrByWidth(Ljava/lang/String;IZ)Ljava/lang/String;"}, at = @At("HEAD"), argsOnly = true)
    private String nyx$text(String text) {
        return NameProtection.INSTANCE.isEnabled() && text != null ? text.replace(Minecraft.getInstance().getUser().getName(), NameProtection.INSTANCE.name.getValue()) : text;
    }
    @ModifyVariable(method = {"width(Lnet/minecraft/network/chat/FormattedText;)I", "split(Lnet/minecraft/network/chat/FormattedText;I)Ljava/util/List;"}, at = @At("HEAD"), argsOnly = true)
    private FormattedText nyx$formatted(FormattedText text) {
        if (!NameProtection.INSTANCE.isEnabled()) return text;
        java.util.List<FormattedText> parts = new java.util.ArrayList<>();
        text.visit((style, part) -> { parts.add(FormattedText.of(nyx$text(part), style)); return java.util.Optional.empty(); }, Style.EMPTY);
        return FormattedText.composite(parts);
    }
    @ModifyVariable(method = {"drawInBatch(Lnet/minecraft/util/FormattedCharSequence;FFIZLorg/joml/Matrix4f;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/gui/Font$DisplayMode;II)I", "width(Lnet/minecraft/util/FormattedCharSequence;)I"}, at = @At("HEAD"), argsOnly = true)
    private FormattedCharSequence nyx$sequence(FormattedCharSequence text) {
        if (!NameProtection.INSTANCE.isEnabled()) return text;
        StringBuilder value = new StringBuilder();
        java.util.List<Style> styles = new java.util.ArrayList<>();
        text.accept((index, style, codepoint) -> { value.appendCodePoint(codepoint); for (int i = 0; i < Character.charCount(codepoint); i++) styles.add(style); return true; });
        String name = Minecraft.getInstance().getUser().getName();
        int start = value.indexOf(name);
        if (start < 0) return text;
        String replacement = NameProtection.INSTANCE.name.getValue();
        while (start >= 0) {
            Style style = styles.get(start);
            value.replace(start, start + name.length(), replacement);
            styles.subList(start, start + name.length()).clear();
            styles.addAll(start, java.util.Collections.nCopies(replacement.length(), style));
            start = value.indexOf(name, start + replacement.length());
        }
        return sink -> {
            for (int i = 0; i < value.length();) {
                int codepoint = value.codePointAt(i);
                if (!sink.accept(i, styles.get(i), codepoint)) return false;
                i += Character.charCount(codepoint);
            }
            return true;
        };
    }
}
