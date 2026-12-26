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
        int x = width / 2 - 155, y = 2;
        var link = field(x, y, "Link do muzyki", c.link, s -> {});
        var title = field(x, y + 22, "Tytuł ręcznie (nieobowiązkowe)", c.title, s -> c.title = s);
        link.setChangedListener(s -> {
            if (!s.trim().equals(c.link)) title.setText("");
            c.link = s.trim();
        });
        button(x, y + 44, () -> "▶ Graj", () -> {
            if (!c.link.isEmpty()) Player.play(c.link, c.title, c.tempo);
        });
        button(x + 160, y + 44, () -> "■ Stop", Player::stop);

        button(x, y + 66, () -> "Czcionka: " + Mod.FONT_NAMES[c.font], () -> c.font = (c.font + 1) % Mod.FONTS.length);
        button(x + 160, y + 66, () -> "Kolor: " + Mod.COLOR_NAMES[c.color], () -> c.color = (c.color + 1) % Mod.COLORS.length);
        button(x, y + 88, () -> "Położenie: " + Mod.POSITIONS[c.position], () -> c.position = (c.position + 1) % 3);
        button(x + 160, y + 88, () -> "Tło: " + (c.background ? "tak" : "nie"), () -> c.background = !c.background);

        stepper(x, y + 110, () -> "Wielkość: " + num(c.size), d -> c.size = clamp(c.size + d * 0.25f, 0.5f, 5));
        stepper(x + 160, y + 110, () -> "Pisanie: " + (c.typing >= 100 ? "od razu" : (int) c.typing + " zn/s"),
                d -> c.typing = clamp(c.typing + d * 10, 10, 100));
        stepper(x, y + 132, () -> "Tempo: " + num(c.tempo), d -> c.tempo = clamp(c.tempo + d * 0.1f, 0.5f, 2));
        stepper(x + 160, y + 132, () -> "Przesunięcie: " + num(c.offset) + " s", d -> c.offset = clamp(c.offset + d * 0.5f, -30, 30));
        stepper(x, y + 154, () -> "Głośność: " + c.volume, d -> {
            c.volume = (int) clamp(c.volume + d * 10, 0, 100);
            Player.volume = c.volume;
        });
        button(x + 160, y + 154, () -> "Cień: " + (c.shadow ? "tak" : "nie"), () -> c.shadow = !c.shadow);
        button(x, y + 176, () -> "Napisy: " + (c.lyrics ? "włączone" : "wyłączone"), () -> c.lyrics = !c.lyrics);
        button(x + 160, y + 176, () -> "Niebo: " + Mod.SKY_NAMES[c.sky], () -> c.sky = (c.sky + 1) % Mod.SKY.length);
        button(x + 80, y + 198, () -> "Styl: " + (!c.inWorld ? "na ekranie" : c.words ? "latające słowa" : "linia w świecie"), () -> {
            if (!c.inWorld) { c.inWorld = true; c.words = true; }
            else if (c.words) c.words = false;
            else c.inWorld = false;
        });
    }

    private static float clamp(float v, float min, float max) {
        return Math.round(Math.max(min, Math.min(max, v)) * 100) / 100f;
    }

    private static String num(float v) { return String.format(Locale.ROOT, "%.2f", v); }

    private TextFieldWidget field(int x, int y, String hint, String value, java.util.function.Consumer<String> set) {
        var f = new TextFieldWidget(textRenderer, x, y, 310, 20, Text.literal(hint));
        f.setMaxLength(500);
        f.setText(value);
        f.setPlaceholder(Text.literal(hint));
        f.setChangedListener(set);
        addDrawableChild(f);
        return f;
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
        context.drawCenteredTextWithShadow(textRenderer, Player.status, width / 2, height - 20, 0xFFFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer, Lyrics.status, width / 2, height - 10, 0xFFFFFF55);
    }

    @Override
    public void removed() { c.save(); }

    @Override
    public boolean shouldPause() { return false; }
}
