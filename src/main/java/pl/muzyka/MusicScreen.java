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

    private static boolean looks = false; // otwarta zakładka

    @Override
    protected void init() {
        int x = width / 2 - 155, y = 22;
        tab(x, "♫ Muzyka", false);
        tab(x + 160, "✦ Wygląd", true);
        y += 26;
        if (!looks) {
            var link = field(x, y, "Link do muzyki", c.link, s -> {});
            var title = field(x, y + 24, "Tytuł ręcznie (nieobowiązkowe)", c.title, s -> c.title = s);
            link.setChangedListener(s -> {
                if (!s.trim().equals(c.link)) title.setText("");
                c.link = s.trim();
            });
            button(x, y + 48, () -> "▶ Graj", () -> {
                if (!c.link.isEmpty()) Player.play(c.link, c.title, c.tempo);
            });
            button(x + 160, y + 48, () -> "■ Stop", Player::stop);
            stepper(x, y + 72, () -> "Głośność: " + c.volume, d -> {
                c.volume = (int) clamp(c.volume + d * 10, 0, 100);
                Player.volume = c.volume;
            });
            stepper(x + 160, y + 72, () -> "Tempo: " + num(c.tempo), d -> c.tempo = clamp(c.tempo + d * 0.1f, 0.5f, 2));
            button(x, y + 96, () -> "Napisy: " + (c.lyrics ? "włączone" : "wyłączone"), () -> c.lyrics = !c.lyrics);
            stepper(x + 160, y + 96, () -> "Przesunięcie: " + num(c.offset) + " s", d -> c.offset = clamp(c.offset + d * 0.5f, -30, 30));
        } else {
            button(x, y, () -> "Styl: " + (!c.inWorld ? "na ekranie" : c.words ? "latające słowa" : "linia w świecie"), () -> {
                if (!c.inWorld) { c.inWorld = true; c.words = true; }
                else if (c.words) c.words = false;
                else c.inWorld = false;
            });
            button(x + 160, y, () -> "Niebo: " + Mod.SKY_NAMES[c.sky], () -> c.sky = (c.sky + 1) % Mod.SKY.length);
            button(x, y + 24, () -> "Czcionka: " + Mod.FONT_NAMES[c.font], () -> c.font = (c.font + 1) % Mod.FONTS.length);
            button(x + 160, y + 24, () -> "Kolor: " + Mod.COLOR_NAMES[c.color], () -> c.color = (c.color + 1) % Mod.COLORS.length);
            stepper(x, y + 48, () -> "Wielkość: " + num(c.size), d -> c.size = clamp(c.size + d * 0.25f, 0.5f, 5));
            stepper(x + 160, y + 48, () -> "Czas słów: " + num(c.life) + " s", d -> c.life = clamp(c.life + d * 0.5f, 1.5f, 8));
            button(x, y + 72, () -> "Nutki: " + (c.notes ? "tak" : "nie"), () -> c.notes = !c.notes);
            button(x + 160, y + 72, () -> "Cień na ekranie: " + (c.shadow ? "tak" : "nie"), () -> c.shadow = !c.shadow);
            button(x, y + 96, () -> "Położenie: " + Mod.POSITIONS[c.position], () -> c.position = (c.position + 1) % 3);
            button(x + 160, y + 96, () -> "Tło na ekranie: " + (c.background ? "tak" : "nie"), () -> c.background = !c.background);
            button(x, y + 144, () -> "Iskry na niebie: " + (c.sparks ? "tak" : "nie"), () -> c.sparks = !c.sparks);
            stepper(x + 160, y + 120, () -> "Odstęp słów: " + num(c.gap), d -> c.gap = clamp(c.gap + d * 0.25f, 0.5f, 2.5f));
            stepper(x, y + 120, () -> "Pisanie: " + (c.typing >= 100 ? "od razu" : (int) c.typing + " zn/s"),
                    d -> c.typing = clamp(c.typing + d * 10, 10, 100));
        }
    }

    private void tab(int x, String name, boolean value) {
        var b = ButtonWidget.builder(Text.literal(name), w -> {
            looks = value;
            clearAndInit();
        }).dimensions(x, 22, 150, 20).build();
        b.active = looks != value;
        addDrawableChild(b);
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
        context.fill(width / 2 - 165, 4, width / 2 + 165, 216, 0xA0100820);
        super.render(context, mouseX, mouseY, delta);
        int rainbow = java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 4000) / 4000f, 0.6f, 1f);
        context.drawCenteredTextWithShadow(textRenderer, "♫ Muzyka z napisami ♫", width / 2, 9, rainbow);
        context.drawCenteredTextWithShadow(textRenderer, Player.status, width / 2, height - 20, 0xFFFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer, Lyrics.status, width / 2, height - 10, 0xFFFFFF55);
    }

    @Override
    public void removed() { c.save(); }

    @Override
    public boolean shouldPause() { return false; }
}
