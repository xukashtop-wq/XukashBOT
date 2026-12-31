package ru.xukash.orehelp;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class OreHelpClient implements ClientModInitializer {
    public record Rank(String symbol, String name, boolean admin) {}
    public static final List<Rank> RANKS = List.of(
        new Rank("ꐓ", "Главный администратор", true),
        new Rank("ꑈ", "Администратор", true),
        new Rank("ꑆ", "Куратор", true),
        new Rank("ꑇ", "Младший администратор", true),
        new Rank("ꑅ", "Главный модератор", true),
        new Rank("ꑄ", "Старший модератор", true),
        new Rank("ꑃ", "Модератор", true),
        new Rank("ꐧ", "Старший хелпер", true),
        new Rank("ꑂ", "Хелпер", true),
        new Rank("ꐦ", "Стажёр", true),
        new Rank("ꐥ", "Медиа+", false),
        new Rank("ꑁ", "Медиа", false),
        new Rank("ꑧ", "Незерит", false),
        new Rank("ꑀ", "Изумруд", false),
        new Rank("ꐻ", "Алмаз", false),
        new Rank("ꐺ", "Золото", false),
        new Rank("ꐹ", "Аметист", false),
        new Rank("ꐸ", "Лазурит", false),
        new Rank("ꐷ", "Медь", false),
        new Rank("ꐶ", "Железо", false),
        new Rank("ꐵ", "Уголь", false)
    );

    private static KeyBinding openKey;
    private static String selectedSymbol = "";
    private static int category = 0;
    private static int index = 0;
    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("orehelp.txt");

    @Override
    public void onInitializeClient() {
        load();
        openKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.orehelp.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.orehelp"
        ));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openKey.wasPressed()) client.setScreen(new RankScreen());
        });
    }

    public static String prefix() { return selectedSymbol.isBlank() ? "" : selectedSymbol + " "; }

    private static void load() {
        try { if (Files.exists(CONFIG)) selectedSymbol = Files.readString(CONFIG, StandardCharsets.UTF_8).trim(); }
        catch (IOException ignored) {}
    }

    private static void save() {
        try { Files.createDirectories(CONFIG.getParent()); Files.writeString(CONFIG, selectedSymbol, StandardCharsets.UTF_8); }
        catch (IOException ignored) {}
    }

    private static final class RankScreen extends Screen {
        private RankScreen() { super(Text.literal("OreHelp")); }
        @Override public boolean shouldPause() { return false; }

        private List<Rank> current() {
            return RANKS.stream().filter(r -> r.admin() == (category == 0)).toList();
        }
        private Rank rank() {
            List<Rank> list = current();
            index = Math.floorMod(index, list.size());
            return list.get(index);
        }
        private void refresh() { clearChildren(); init(); }

        @Override protected void init() {
            int cx = width / 2;
            int top = height / 2 - 88;
            addDrawableChild(ButtonWidget.builder(Text.literal(category == 0 ? "АДМИНЫ" : "ДОНАТЫ"), b -> {
                category = 1 - category; index = 0; refresh();
            }).dimensions(cx - 145, top, 290, 22).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("◀"), b -> { index--; refresh(); })
                .dimensions(cx - 145, top + 36, 42, 24).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("▶"), b -> { index++; refresh(); })
                .dimensions(cx + 103, top + 36, 42, 24).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Выбрать этот ранг"), b -> {
                selectedSymbol = rank().symbol(); save(); refresh();
            }).dimensions(cx - 105, top + 72, 210, 24).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Убрать ранг"), b -> {
                selectedSymbol = ""; save(); refresh();
            }).dimensions(cx - 105, top + 104, 210, 22).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Закрыть"), b -> close())
                .dimensions(cx - 50, top + 140, 100, 20).build());
        }

        @Override public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
            renderBackground(ctx, mouseX, mouseY, delta);
            int cx = width / 2, top = height / 2 - 88;
            ctx.fill(cx - 165, top - 28, cx + 165, top + 174, 0xF0181B20);
            ctx.fill(cx - 165, top - 28, cx + 165, top - 25, 0xFFE0AE45);
            ctx.drawCenteredTextWithShadow(textRenderer, "OreHelp · ЛОКАЛЬНЫЙ РАНГ", cx, top - 16, 0xFFFFC85A);
            Rank r = rank();
            ctx.drawCenteredTextWithShadow(textRenderer, r.symbol() + "  " + r.name(), cx, top + 43, 0xFFFFFFFF);
            ctx.drawCenteredTextWithShadow(textRenderer, "Сейчас: " + (selectedSymbol.isEmpty() ? "без ранга" : selectedSymbol), cx, top + 130, 0xFFB7C0CC);
            ctx.drawCenteredTextWithShadow(textRenderer, "Только локальное отображение · серверные права не меняются", cx, top + 160, 0xFF929BA7);
            super.render(ctx, mouseX, mouseY, delta);
        }
    }
}