package ru.xukash.orehelp.mixin;

import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.Text;
import net.minecraft.text.MutableText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.xukash.orehelp.OreHelpClient;

@Mixin(Team.class)
public abstract class TeamMixin {
    @Inject(method = "decorateName", at = @At("RETURN"), cancellable = true)
    private static void orehelp$decorateOwnScoreboardName(Scoreboard scoreboard, String name,
            CallbackInfoReturnable<MutableText> cir) {
        var client = net.minecraft.client.MinecraftClient.getInstance();
        if (client.getSession() != null && name.equals(client.getSession().getUsername())) {
            String prefix = OreHelpClient.prefix();
            if (!prefix.isEmpty()) cir.setReturnValue(Text.literal(prefix).append(cir.getReturnValue()));
        }
    }
}