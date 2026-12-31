package ru.xukash.orehelp.mixin;

import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.xukash.orehelp.OreHelpClient;

@Mixin(PlayerListHud.class)
public abstract class PlayerListHudMixin {
    @Inject(method = "getPlayerName", at = @At("RETURN"), cancellable = true)
    private void orehelp$decorateOwnTabName(PlayerListEntry entry, CallbackInfoReturnable<Text> cir) {
        if (entry != null && entry.getProfile().getName().equals(
            net.minecraft.client.MinecraftClient.getInstance().getSession().getUsername())) {
            String prefix = OreHelpClient.prefix();
            if (!prefix.isEmpty()) cir.setReturnValue(Text.literal(prefix).append(cir.getReturnValue()));
        }
    }
}