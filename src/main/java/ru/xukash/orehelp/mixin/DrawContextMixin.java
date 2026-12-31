package ru.xukash.orehelp.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import ru.xukash.orehelp.OreHelpClient;

@Mixin(DrawContext.class)
public abstract class DrawContextMixin {
    @ModifyVariable(
        method = "drawTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/Text;III)I",
        at = @At("HEAD"),
        argsOnly = true,
        ordinal = 0
    )
    private Text orehelp$decorateSidebarNickname(Text text) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getSession() == null || text == null) return text;

        String username = client.getSession().getUsername();
        String value = text.getString();
        String prefix = OreHelpClient.prefix();
        if (!prefix.isEmpty() && value.startsWith("Ник:") && value.contains(username)
                && !value.contains(prefix + username)) {
            return Text.literal(value.replace(username, prefix + username));
        }
        return text;
    }
}
