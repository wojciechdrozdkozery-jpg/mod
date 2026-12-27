package pl.muzyka;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.*;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import java.nio.file.Files;

public class Mod implements ClientModInitializer {
    static Config config;
    static final String[] FONTS = {"default", "uniform", "muzyka:roboto", "muzyka:poppins", "muzyka:bebas", "muzyka:comic", "muzyka:lobster", "muzyka:pacifico", "muzyka:bungee"};
    static final String[] FONT_NAMES = {"Minecraft", "Minecraft cienka", "Roboto", "Poppins", "Bebas", "Comic", "Lobster", "Pacifico", "Bungee"};
    static final int[] COLORS = {0xFFFFFF, 0xFFFF55, 0x55FF55, 0x55FFFF, 0xFF55FF, 0xFF5555, -1, 0x4460F0};
    static final String[] COLOR_NAMES = {"Biały", "Żółty", "Zielony", "Błękitny", "Różowy", "Czerwony", "Tęcza", "Niebieski"};
    static final String[] POSITIONS = {"Dół", "Środek", "Góra"};

    static final int[] SKY = {0, 0xC02020, 0xFF8020, 0xFFE040, 0x30C050, 0x40E0FF, 0x7030C0, 0xFF70C0, 0x000000, -1, -2, -3, -4, -5};
    static final String[] SKY_NAMES = {"Normalne", "Czerwone", "Pomarańcz", "Żółte", "Zielone", "Błękitne", "Fiolet", "Różowe", "Czarne", "Tęcza", "Zachód", "Galaktyka", "Zorza", "Wata cukrowa"};

    @Override
    public void onInitializeClient() {
        Config.dir = FabricLoader.getInstance().getConfigDir().resolve("muzyka");
        try { Files.createDirectories(Config.dir); } catch (Exception ignored) {}
        config = Config.load();
        Player.volume = config.volume;

        var category = KeyBinding.Category.create(Identifier.of("muzyka", "main"));
        var key = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.muzyka.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_M, category));
        Extras.init(category);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (key.wasPressed()) client.setScreen(new MusicScreen());
            Player.setPaused(client.isPaused());
            Spotify.tick();
            Recorder.tick(client);
            Hologram.tick(client);
            Fx.tick(client);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> Player.stop());
        // efekt przy zniszczeniu bloku
        net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents.AFTER.register((world, player, pos, state) -> {
            if (config.breakFx == 0) return;
            var type = switch (config.breakFx) {
                case 1 -> net.minecraft.particle.ParticleTypes.NOTE;
                case 2 -> net.minecraft.particle.ParticleTypes.HEART;
                default -> net.minecraft.particle.ParticleTypes.END_ROD;
            };
            var random = world.getRandom();
            for (int i = 0; i < 8; i++)
                world.addParticleClient(type, pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(),
                        pos.getZ() + random.nextDouble(), random.nextDouble() - 0.5, 0.05, random.nextDouble() - 0.5);
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            Recorder.stop();
            Player.stop();
        });
        HudElementRegistry.addLast(Identifier.of("muzyka", "lyrics"), (context, counter) -> {
            draw(context);
            Hud.draw(context);
            Extras.hud(context);
            Translate.draw(context);
        });
    }

    /** Aktualnie widoczny fragment napisów albo null. */
    static String line() {
        double pos = Player.position();
        if (!config.lyrics || pos < 0) return null;
        double time = pos + config.offset;
        Lyrics.Line current = null;
        for (Lyrics.Line l : Lyrics.lines) {
            if (l.time() > time) break;
            current = l;
        }
        if (current == null || current.text().isEmpty()) return null;
        String text = current.text();
        int shown = config.typing >= 100 ? text.length()
                : (int) Math.min(text.length(), (time - current.time()) * config.typing);
        return shown <= 0 ? null : text.substring(0, shown);
    }

    static int color() {
        int rgb = COLORS[config.color];
        return rgb != -1 ? rgb
                : java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 3000) / 3000f, 0.7f, 1f) & 0xFFFFFF;
    }

    static Style style() {
        return Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of(FONTS[config.font])));
    }

    private static void draw(DrawContext context) {
        String visible = line();
        if (config.inWorld || visible == null) return;

        var client = MinecraftClient.getInstance();
        var renderer = client.textRenderer;
        Text part = Text.literal(visible).setStyle(style());

        int sw = context.getScaledWindowWidth(), sh = context.getScaledWindowHeight();
        int width = renderer.getWidth(part);
        float scale = Math.min(config.size, (sw - 20f) / Math.max(1, width));
        float y = config.position == 0 ? sh - 75 - 9 * scale : config.position == 1 ? sh * 0.6f : 30;
        int rgb = color();

        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(sw / 2f, y);
        matrices.scale(scale, scale);
        if (config.background) context.fill(-width / 2 - 3, -3, width / 2 + 3, 11, 0x90000000);
        context.drawText(renderer, part, -width / 2, 0, 0xFF000000 | rgb, config.shadow);
        matrices.popMatrix();
    }
}
