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
        if (c.fps) item(context, Text.literal("FPS: " + client.getCurrentFps()), c.fpsX, c.fpsY, 0x55FF55);
        if (c.smallText) {
            String line = current();
            if (line == null && editing) line = "Tu będzie tekst piosenki";
            if (line != null) item(context, Text.literal(line).setStyle(Mod.style()), c.textX, c.textY, Mod.color());
        }
        if (c.songTitle) {
            String title = Player.status.startsWith("Gra: ") ? "♫ " + Player.status.substring(5)
                    : editing ? "♫ Tytuł piosenki" : null;
            if (title != null) item(context, Text.literal(title), c.titleX, c.titleY, 0xFFFFFF);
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
