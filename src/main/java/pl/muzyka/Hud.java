package pl.muzyka;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/** FPS, mały tekst piosenki i tytuł - każdy można przeciągnąć w dowolne miejsce. */
public class Hud {
    static void draw(DrawContext context) {
        var c = Mod.config;
        var client = MinecraftClient.getInstance();
        boolean editing = client.currentScreen instanceof DragScreen;
        Video.draw(context);
        if (c.equalizer) equalizer(context);
        if (c.fps) item(context, Text.literal("FPS: " + client.getCurrentFps()), c.fpsX, c.fpsY, 0x55FF55);
        if (c.smallText) {
            String line = current();
            if (line == null && editing) line = L.tr("Tu będzie tekst piosenki");
            if (line != null) item(context, Text.literal(line).setStyle(Mod.style()), c.textX, c.textY, Mod.color());
        }
        if (c.songTitle) {
            String title = Player.status.startsWith("Gra: ") ? "♫ " + Player.status.substring(5)
                    : editing ? L.tr("♫ Tytuł piosenki") : null;
            if (title != null) item(context, Text.literal(title), c.titleX, c.titleY, 0xFFFFFF);
        }
    }

    private static final float[] bars = new float[24];
    private static long lastBar;

    private static void equalizer(DrawContext context) {
        if (Player.playing.isEmpty() || Player.position() < 0) return;
        long now = System.currentTimeMillis();
        if (now - lastBar > 40 && !MinecraftClient.getInstance().isPaused()) {
            lastBar = now;
            System.arraycopy(bars, 1, bars, 0, bars.length - 1);
            bars[bars.length - 1] = Math.min(1, Player.level);
        }
        int left = context.getScaledWindowWidth() / 2 - bars.length * 4;
        int bottom = context.getScaledWindowHeight() - 62;
        for (int i = 0; i < bars.length; i++) {
            int rgb = java.awt.Color.HSBtoRGB(i / 24f + (now % 4000) / 4000f, 0.7f, 1f);
            int height = 1 + (int) (bars[i] * 22);
            context.fill(left + i * 8, bottom - height, left + i * 8 + 6, bottom, 0xC0000000 | (rgb & 0xFFFFFF));
        }
    }

    private static String current() {
        double pos = Player.position();
        if (pos < 0 || !Mod.config.lyrics) return null;
        String text = null;
        for (var line : Lyrics.lines) {
            if (line.time() > pos + Mod.config.offset) break;
            text = line.text();
        }
        return text == null || text.isBlank() ? null : text;
    }

    private static void item(DrawContext context, Text text, float fx, float fy, int rgb) {
        var renderer = MinecraftClient.getInstance().textRenderer;
        int sw = context.getScaledWindowWidth(), sh = context.getScaledWindowHeight();
        int width = renderer.getWidth(text);
        float scale = Math.min(Mod.config.hudSize, (sw - 8f) / Math.max(1, width));
        float half = width * scale / 2 + 3;
        float x = Math.max(half, Math.min(sw - half, fx * sw));
        float y = Math.max(2, Math.min(sh - 10 * scale - 2, fy * sh));
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(x, y);
        matrices.scale(scale, scale);
        context.fill(-width / 2 - 3, -2, width / 2 + 3, 10, 0x70000000);
        context.drawText(renderer, text, -width / 2, 0, 0xFF000000 | rgb, true);
        matrices.popMatrix();
    }
}
