package top.xukash.xukashbot;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import java.util.Random;

public class XukashBotClient implements ClientModInitializer {
    private static KeyBinding menuKey;
    private static boolean enabled = false;
    private static boolean follow = false;
    private static int ticks = 0;
    private static int direction = 0;
    private static final Random RANDOM = new Random();
    @Override public void onInitializeClient() {
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.xukashbot.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, KeyBinding.Category.create(Identifier.of("xukashbot", "main")) ));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.wasPressed()) client.setScreen(new BotScreen());
            if (!enabled || client.player == null || client.currentScreen != null) return;
            if (++ticks >= 50) { ticks = 0; direction = RANDOM.nextInt(5); }
            client.options.forwardKey.setPressed(direction == 0 || direction == 1);
            client.options.backKey.setPressed(direction == 2);
            client.options.leftKey.setPressed(direction == 3);
            client.options.rightKey.setPressed(direction == 4);
            client.options.jumpKey.setPressed(false);
            client.options.attackKey.setPressed(false);
            client.options.useKey.setPressed(false);
        });
    }
    public static boolean enabled() { return enabled; }
    public static boolean follow() { return follow; }
    public static void toggleEnabled() { enabled = !enabled; if (!enabled) release(); }
    public static void toggleMode() { follow = !follow; }
    public static void release() {
        MinecraftClient c = MinecraftClient.getInstance();
        c.options.forwardKey.setPressed(false); c.options.backKey.setPressed(false);
        c.options.leftKey.setPressed(false); c.options.rightKey.setPressed(false);
    }
}
