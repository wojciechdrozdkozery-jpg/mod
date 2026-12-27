package pl.muzyka;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Przeciąganie napisów na ekranie myszką. */
public class DragScreen extends Screen {
    private int held = -1;
    private boolean wasDown = true;

    DragScreen() { super(Text.literal("Przesuwanie")); }

    @Override
    protected void init() {
        addDrawableChild(ButtonWidget.builder(Text.literal(L.tr("Gotowe")), b -> client.setScreen(new MusicScreen()))
                .dimensions(width / 2 - 50, height - 60, 100, 20).build());
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {}

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, L.tr("Chwyć napis myszką i przeciągnij"), width / 2, height / 2, 0xFFFFFFFF);
        var c = Mod.config;
        boolean down = GLFW.glfwGetMouseButton(client.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        if (down && !wasDown) {
            float[][] items = {{c.fpsX, c.fpsY}, {c.textX, c.textY}, {c.titleX, c.titleY}, {c.videoX, c.videoY}};
            boolean[] visible = {c.fps, c.smallText, c.songTitle, c.video == 3};
            double best = 40;
            for (int i = 0; i < items.length; i++) {
                double distance = Math.hypot((mouseX - items[i][0] * width) / 3, mouseY - items[i][1] * height - 4);
                if (visible[i] && distance < best) { best = distance; held = i; }
            }
        }
        if (!down) held = -1;
        wasDown = down;
        float x = (float) mouseX / width, y = (float) (mouseY - 4) / height;
        if (held == 0) { c.fpsX = x; c.fpsY = y; }
        if (held == 1) { c.textX = x; c.textY = y; }
        if (held == 2) { c.titleX = x; c.titleY = y; }
        if (held == 3) { c.videoX = x; c.videoY = y; }
    }

    @Override
    public void removed() { Mod.config.save(); }

    @Override
    public boolean shouldPause() { return false; }
}
