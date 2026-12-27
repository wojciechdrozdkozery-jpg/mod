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

    private final long opened = System.currentTimeMillis();
    private static float underline = -1;

    MusicScreen() { super(Text.literal("Muzyka")); }

    private static int page = 0; // otwarta zakładka
    private static final String[] TABS = {"Muzyka", "Wygląd", "Niebo", "Ekran", "Film", "Spotify", "Bajery"};
    private static final String[] VIDEO = {"wyłączony", "w rogu", "przede mną", "własne miejsce"};
    private static final String[] SWINGS = {"zwykłe", "obrót", "mocne", "pchnięcie", "podskok", "młynek", "cięcie", "z góry", "fala"};
    private static final String[] ANIMS = {"wyskok", "spadanie", "z ziemi", "wir", "przybliżenie", "gumka", "fala"};
    private static final String[] TRAILS = {"brak", "nutki", "serduszka", "iskry"};

    @Override
    protected void init() {
        int x = width / 2 - 155, right = x + 160, y = 48;
        for (int i = 0; i < TABS.length; i++) {
            int tab = i;
            var b = ButtonWidget.builder(Text.literal(L.tr(TABS[i])), w -> {
                page = tab;
                clearAndInit();
            }).dimensions(x + i * 44, 22, 43, 20).build();
            b.active = page != i;
            addDrawableChild(b);
        }
        addDrawableChild(ButtonWidget.builder(Text.literal(c.lang == 0 ? "EN" : "PL"), w -> {
            c.lang = 1 - c.lang;
            clearAndInit();
        }).dimensions(width / 2 + 128, 5, 30, 15).build());
        if (page == 0) {
            var link = field(x, y, "Link albo nazwa piosenki", c.link, s -> {});
            var title = field(x, y + 24, "Tytuł ręcznie (nieobowiązkowe)", c.title, s -> c.title = s);
            link.setChangedListener(s -> {
                if (!s.trim().equals(c.link)) title.setText("");
                c.link = s.trim();
            });
            button(x, y + 48, () -> "▶ Graj", () -> {
                if (!c.link.isEmpty()) Player.play(c.link, c.title, c.tempo);
            });
            button(right, y + 48, () -> "■ Stop", Player::stop);
            stepper(x, y + 72, () -> "Głośność: " + c.volume, d -> {
                c.volume = (int) clamp(c.volume + d * 10, 0, 100);
                Player.volume = c.volume;
            });
            stepper(right, y + 72, () -> "Tempo: " + num(c.tempo), d -> c.tempo = clamp(c.tempo + d * 0.1f, 0.5f, 2));
            button(x, y + 96, () -> "Napisy: " + (c.lyrics ? "włączone" : "wyłączone"), () -> c.lyrics = !c.lyrics);
            stepper(right, y + 96, () -> "Przesunięcie: " + num(c.offset) + " s", d -> c.offset = clamp(c.offset + d * 0.5f, -30, 30));
            button(x, y + 120, () -> "Tłumaczenie PL: " + yes(c.translate), () -> c.translate = !c.translate);
            button(right, y + 120, () -> "Waypointy i dodatki (B)", () -> client.setScreen(new ExtraScreen()));
        } else if (page == 1) {
            button(x, y, () -> "Styl: " + (!c.inWorld ? "na ekranie" : c.words ? "latające słowa" : "linia w świecie"), () -> {
                if (!c.inWorld) { c.inWorld = true; c.words = true; }
                else if (c.words) c.words = false;
                else c.inWorld = false;
            });
            button(right, y, () -> "Słowa: " + (c.follow ? "idą ze mną" : "zostają"), () -> c.follow = !c.follow);
            button(x, y + 24, () -> "Czcionka: " + Mod.FONT_NAMES[c.font], () -> c.font = (c.font + 1) % Mod.FONTS.length);
            button(right, y + 24, () -> "Kolor: " + Mod.COLOR_NAMES[c.color], () -> c.color = (c.color + 1) % Mod.COLORS.length);
            stepper(x, y + 48, () -> "Wielkość: " + num(c.size), d -> c.size = clamp(c.size + d * 0.25f, 0.5f, 5));
            button(right, y + 48, () -> "Położenie: " + Mod.POSITIONS[c.position], () -> c.position = (c.position + 1) % 3);
            stepper(x, y + 72, () -> "Czas słów: " + num(c.life) + " s", d -> c.life = clamp(c.life + d * 0.5f, 1.5f, 8));
            stepper(right, y + 72, () -> "Odstęp słów: " + num(c.gap), d -> c.gap = clamp(c.gap + d * 0.25f, 0.5f, 2.5f));
            button(x, y + 96, () -> "Cień na ekranie: " + (c.shadow ? "tak" : "nie"), () -> c.shadow = !c.shadow);
            button(right, y + 96, () -> "Tło na ekranie: " + (c.background ? "tak" : "nie"), () -> c.background = !c.background);
            stepper(x, y + 120, () -> "Pisanie: " + (c.typing >= 100 ? "od razu" : (int) c.typing + " zn/s"),
                    d -> c.typing = clamp(c.typing + d * 10, 10, 100));
            stepper(right, y + 120, () -> "Odległość: " + num(c.distance), d -> c.distance = clamp(c.distance + d, 3, 20));
        } else if (page == 2) {
            button(x, y, () -> "Kolor nieba: " + Mod.SKY_NAMES[c.sky], () -> c.sky = (c.sky + 1) % Mod.SKY.length);
            button(right, y, () -> "Zorza polarna: " + yes(c.aurora), () -> c.aurora = !c.aurora);
            button(x, y + 24, () -> "Spadające gwiazdy: " + yes(c.shooting), () -> c.shooting = !c.shooting);
            button(right, y + 24, () -> "Iskry na niebie: " + yes(c.sparks), () -> c.sparks = !c.sparks);
            button(x, y + 48, () -> "Nutki przy słowach: " + yes(c.notes), () -> c.notes = !c.notes);
            button(right, y + 48, () -> "Aura: " + TRAILS[c.trail], () -> c.trail = (c.trail + 1) % TRAILS.length);
        } else if (page == 3) {
            button(x, y, () -> "FPS: " + yes(c.fps), () -> c.fps = !c.fps);
            button(right, y, () -> "Mały tekst: " + yes(c.smallText), () -> c.smallText = !c.smallText);
            button(x, y + 24, () -> "Tytuł piosenki: " + yes(c.songTitle), () -> c.songTitle = !c.songTitle);
            stepper(right, y + 24, () -> "Rozmiar: " + num(c.hudSize), d -> c.hudSize = clamp(c.hudSize + d * 0.1f, 0.5f, 2));
            button(x + 80, y + 48, () -> "✥ Przesuń napisy", () -> client.setScreen(new DragScreen()));
            for (int i = 0; i < 3; i++) {
                int slot = i;
                button(x, y + 76 + i * 22, () -> "Zapisz kombinację " + (slot + 1), () -> c.savePreset(slot));
                button(right, y + 76 + i * 22, () -> c.presets[slot] == null ? "(puste)" : "Wczytaj " + (slot + 1),
                        () -> c.loadPreset(slot));
            }
        } else if (page == 4) {
            button(x, y, () -> "Film: " + VIDEO[c.video], () -> {
                c.video = (c.video + 1) % VIDEO.length;
                c.spotify = false;
            });
            button(right, y, () -> "✥ Przesuń film", () -> {
                c.video = 3;
                client.setScreen(new DragScreen());
            });
            stepper(x, y + 24, () -> "Rozmiar: " + num(c.videoSize), d -> c.videoSize = clamp(c.videoSize + d * 0.05f, 0.15f, 0.5f));
            stepper(right, y + 24, () -> "Oddalenie: " + num(c.videoDistance), d -> c.videoDistance = clamp(c.videoDistance + d * 0.25f, 0.75f, 4));
        } else if (page == 5) {
            field(x, y, "Client ID ze Spotify", c.clientId, s -> c.clientId = s.trim());
            button(x, y + 24, () -> "Zaloguj", () -> SpotifyApi.login(c.clientId));
            button(right, y + 24, () -> "Wyloguj", SpotifyApi::logout);
            button(x, y + 48, () -> "Napisy ze Spotify: " + yes(c.spotify), () -> {
                c.spotify = !c.spotify;
                if (c.spotify) c.video = 0;
            });
            button(right, y + 48, () -> "⏯ Pauza / Graj", () -> Spotify.control("toggle"));
            button(x, y + 72, () -> "⏮ Poprzednia", () -> Spotify.control("previous"));
            button(right, y + 72, () -> "⏭ Następna", () -> Spotify.control("next"));
        } else {
            button(x, y, () -> "Machanie: " + SWINGS[c.swing], () -> c.swing = (c.swing + 1) % SWINGS.length);
            button(right, y, () -> "Po zniszczeniu: " + TRAILS[c.breakFx], () -> c.breakFx = (c.breakFx + 1) % TRAILS.length);
            button(x, y + 24, () -> "Equalizer: " + yes(c.equalizer), () -> c.equalizer = !c.equalizer);
            button(x, y + 56, () -> "Motyw: " + Config.THEMES[c.theme], () -> {
                c.theme = (c.theme + 1) % Config.THEMES.length;
                c.applyTheme();
            });
            button(right, y + 56, () -> "Użyj tego motywu", c::applyTheme);
            button(x, y + 112, () -> "Finał piosenki: " + yes(c.finale), () -> c.finale = !c.finale);
            button(right, y + 112, () -> "Neonowa droga: " + yes(c.floor), () -> c.floor = !c.floor);
            button(x, y + 136, () -> "Animacja słów: " + ANIMS[c.anim], () -> c.anim = (c.anim + 1) % ANIMS.length);
            button(right, y + 136, () -> "★ Pokaż finał", () -> {
                client.setScreen(null);
                Fx.finale(Lyrics.title);
            });
            button(x + 80, y + 88, () -> Recorder.active() ? "■ Zakończ nagranie" : "● Nagraj ekran (F8)", () -> {
                client.setScreen(null); // menu nie trafia na nagranie
                Recorder.toggle();
            });
        }
    }

    private static String yes(boolean value) { return value ? "tak" : "nie"; }

    private static float clamp(float v, float min, float max) {
        return Math.round(Math.max(min, Math.min(max, v)) * 100) / 100f;
    }

    private static String num(float v) { return String.format(Locale.ROOT, "%.2f", v); }

    private TextFieldWidget field(int x, int y, String hint, String value, java.util.function.Consumer<String> set) {
        var f = new TextFieldWidget(textRenderer, x, y, 310, 20, Text.literal(L.tr(hint)));
        f.setMaxLength(500);
        f.setText(value);
        f.setPlaceholder(Text.literal(L.tr(hint)));
        f.setChangedListener(set);
        addDrawableChild(f);
        return f;
    }

    private void button(int x, int y, Supplier<String> label, Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(L.tr(label.get())), b -> {
            action.run();
            b.setMessage(Text.literal(L.tr(label.get())));
            if (page == 3 && client.currentScreen == this) clearAndInit();
        }).dimensions(x, y, 150, 20).build());
    }

    private void stepper(int x, int y, Supplier<String> label, java.util.function.IntConsumer change) {
        var middle = ButtonWidget.builder(Text.literal(L.tr(label.get())), b -> {}).dimensions(x + 22, y, 106, 20).build();
        middle.active = false;
        addDrawableChild(middle);
        for (int d : new int[]{-1, 1}) {
            addDrawableChild(ButtonWidget.builder(Text.literal(d < 0 ? "-" : "+"), b -> {
                change.accept(d);
                middle.setMessage(Text.literal(L.tr(label.get())));
            }).dimensions(d < 0 ? x : x + 130, y, 20, 20).build());
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        int left = width / 2 - 166, end = width / 2 + 166;
        long now = System.currentTimeMillis();
        for (int i = 0; i < 14; i++) {
            int nx = (i * 97 + 13) % Math.max(1, width);
            int ny = height - (int) ((now / (25 + i % 5 * 8) + i * 53) % (height + 20));
            int tint = java.awt.Color.HSBtoRGB(i / 14f, 0.6f, 1f) & 0xFFFFFF;
            context.drawTextWithShadow(textRenderer, i % 2 == 0 ? "♪" : "♫", nx, ny, 0x90000000 | tint);
        }
        double open = Math.min(1, (now - opened) / 250.0);
        float slide = (float) (-60 * Math.pow(1 - open, 3));
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(0, slide);
        context.fillGradient(left, 2, end, 218, 0xE01A0B33, 0xE0071A2E);
        int rainbow = 0xFF000000 | java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 4000) / 4000f, 0.6f, 1f);
        context.fill(left, 2, end, 4, rainbow);
        context.fill(left, 216, end, 218, rainbow);
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, L.tr("♫ Muzyka z napisami ♫"), width / 2, 9, rainbow);
        if (page == 5) {
            context.drawCenteredTextWithShadow(textRenderer, L.tr(SpotifyApi.message), width / 2, 148, 0xFFFFFF55);
            context.drawCenteredTextWithShadow(textRenderer, "Redirect URI: http://127.0.0.1:8888/callback", width / 2, 164, 0xFFAAAAAA);
        }
        context.drawCenteredTextWithShadow(textRenderer, L.tr(Player.status), width / 2, height - 20, 0xFFFFFFFF);
        float target = width / 2 - 155 + page * 44;
        underline = underline < 0 ? target : underline + (target - underline) * Math.min(1, delta * 0.5f);
        context.fill((int) underline, 43, (int) underline + 43, 45, rainbow);
        context.drawCenteredTextWithShadow(textRenderer, L.tr(Lyrics.status), width / 2, height - 10, 0xFFFFFF55);
        context.getMatrices().popMatrix();
    }

    @Override
    public void removed() { c.save(); }

    @Override
    public boolean shouldPause() { return false; }
}
