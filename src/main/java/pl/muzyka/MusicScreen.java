package pl.muzyka;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import java.util.Locale;
import java.util.function.Supplier;

public class MusicScreen extends Screen {
    private final Config c = Mod.config;

    MusicScreen() { super(Text.literal("Muzyka")); }

    @Override
    protected void init() {
        int x = width / 2 - 155, y = 8;
        field(x, y, "Link do muzyki", c.link, s -> c.link = s.trim());
        field(x, y + 24, "Wykonawca i tytuł (opcjonalnie)", c.title, s -> c.title = s);
        button(x, y + 48, () -> "▶ Graj", () -> {
            if (!c.link.isEmpty()) Player.play(c.link, c.title, c.tempo);
        });
        button(x + 160, y + 48, () -> "■ Stop", Player::stop);

        button(x, y + 72, () -> "Czcionka: " + Mod.FONT_NAMES[c.font], () -> c.font = (c.font + 1) % Mod.FONTS.length);
        button(x + 160, y + 72, () -> "Kolor: " + Mod.COLOR_NAMES[c.color], () -> c.color = (c.color + 1) % Mod.COLORS.length);
        button(x, y + 96, () -> "Położenie: " + Mod.POSITIONS[c.position], () -> c.position = (c.position + 1) % 3);
        button(x + 160, y + 96, () -> "Tło: " + (c.background ? "tak" : "nie"), () -> c.background = !c.background);

        stepper(x, y + 120, () -> "Wielkość: " + num(c.size), d -> c.size = clamp(c.size + d * 0.25f, 0.5f, 5));
        stepper(x + 160, y + 120, () -> "Pisanie: " + (c.typing >= 100 ? "od razu" : (int) c.typing + " zn/s"),
                d -> c.typing = clamp(c.typing + d * 10, 10, 100));
        stepper(x, y + 144, () -> "Tempo: " + num(c.tempo), d -> c.tempo = clamp(c.tempo + d * 0.1f, 0.5f, 2));
        stepper(x + 160, y + 144, () -> "Przesunięcie: " + num(c.offset) + " s", d -> c.offset = clamp(c.offset + d * 0.5f, -30, 30));
        stepper(x, y + 168, () -> "Głośność: " + c.volume, d -> {
            c.volume = (int) clamp(c.volume + d * 10, 0, 100);
            Player.volume = c.volume;
        });
        button(x + 160, y + 168, () -> "Cień: " + (c.shadow ? "tak" : "nie"), () -> c.shadow = !c.shadow);
        button(x, y + 192, () -> "Napisy: " + (c.lyrics ? "włączone" : "wyłączone"), () -> c.lyrics = !c.lyrics);
        button(x + 160, y + 192, () -> "Niebo: " + Mod.SKY_NAMES[c.sky], () -> c.sky = (c.sky + 1) % Mod.SKY.length);
    }

    private static float clamp(float v, float min, float max) {
        return Math.round(Math.max(min, Math.min(max, v)) * 100) / 100f;
    }

    private static String num(float v) { return String.format(Locale.ROOT, "%.2f", v); }

    private void field(int x, int y, String hint, String value, java.util.function.Consumer<String> set) {
        var f = new TextFieldWidget(textRenderer, x, y, 310, 20, Text.literal(hint));
        f.setMaxLength(500);
        f.setText(value);
        f.setPlaceholder(Text.literal(hint));
        f.setChangedListener(set);
        addDrawableChild(f);
    }

    private void button(int x, int y, Supplier<String> label, Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label.get()), b -> {
            action.run();
            b.setMessage(Text.literal(label.get()));
        }).dimensions(x, y, 150, 20).build());
    }

    private void stepper(int x, int y, Supplier<String> label, java.util.function.IntConsumer change) {
        var middle = ButtonWidget.builder(Text.literal(label.get()), b -> {}).dimensions(x + 22, y, 106, 20).build();
        middle.active = false;
        addDrawableChild(middle);
        for (int d : new int[]{-1, 1}) {
            addDrawableChild(ButtonWidget.builder(Text.literal(d < 0 ? "-" : "+"), b -> {
                change.accept(d);
                middle.setMessage(Text.literal(label.get()));
            }).dimensions(d < 0 ? x : x + 130, y, 20, 20).build());
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, Player.status, width / 2, 222, 0xFFFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer, Lyrics.status, width / 2, 232, 0xFFFFFF55);
    }

    @Override
    public void removed() { c.save(); }

    @Override
    public boolean shouldPause() { return false; }
}
