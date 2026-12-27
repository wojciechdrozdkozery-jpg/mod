package pl.muzyka;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import java.util.function.Consumer;

public class ExtraScreen extends Screen {
    private static final String[] TABS = {"Punkty", "Bindy", "Notatki", "Opcje", "Więcej", "Czat", "Styl"};
    private static int tab = 0;
    private String name = "";

    ExtraScreen() { super(Text.literal("Dodatki")); }

    @Override
    protected void init() {
        int x = width / 2 - 154;
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            button(x + i * 44, 10, 43, TABS[i], () -> { tab = index; clearAndInit(); }).active = tab != i;
        }
        Data d = Extras.data;
        if (tab == 0) {
            field(x, 38, 200, "Nazwa, np. dom", name, s -> name = s);
            button(x + 204, 38, 104, "Dodaj tutaj", () -> {
                if (client.player == null || client.world == null) return;
                var p = new Data.Point();
                p.name = name.isBlank() ? "Punkt " + (d.points.size() + 1) : name;
                p.dim = Extras.dimension(client);
                p.x = client.player.getBlockX();
                p.y = client.player.getBlockY();
                p.z = client.player.getBlockZ();
                d.points.add(p);
                name = "";
                clearAndInit();
            });
            int y = 64;
            for (int i = Math.max(0, d.points.size() - 7); i < d.points.size(); i++) {
                var p = d.points.get(i);
                button(x, y, 308, "✕ " + p.name + "  " + p.x + " " + p.y + " " + p.z + " (" + p.dim + ")",
                        () -> { d.points.remove(p); clearAndInit(); });
                y += 22;
            }
        } else if (tab == 1) {
            for (int i = 0; i < 10; i++) {
                int n = i;
                field(x + i / 5 * 156, 38 + i % 5 * 24, 152, "Bind " + (i + 1) + ": /komenda", d.binds[i], s -> d.binds[n] = s);
            }
        } else if (tab == 2) {
            for (int i = 0; i < 5; i++) {
                int n = i;
                field(x, 38 + i * 24, 308, "Notatka " + (i + 1), d.notes[i], s -> d.notes[n] = s);
            }
        } else if (tab == 4) {
            int r = x + 156;
            String[] bass = {"wył.", "lekki", "mocny", "bardzo mocny"};
            button(x, 38, 152, "Bas: " + bass[d.bass], () -> { d.bass = (d.bass + 1) % 4; clearAndInit(); });
            button(r, 38, 152, "Tłumacz na: " + d.lang, () -> {
                var langs = java.util.List.of("pl", "en", "de", "es", "fr", "uk");
                d.lang = langs.get((langs.indexOf(d.lang) + 1) % langs.size());
                clearAndInit();
            });
            toggle(x, 60, "Bez trzęsienia", d.noShake, () -> {
                d.noShake = !d.noShake;
                client.options.getBobView().setValue(!d.noShake);
                client.options.getDamageTiltStrength().setValue(d.noShake ? 0.0 : 1.0);
                client.options.write();
            });
            toggle(r, 60, "Bez dyni na oczach", d.noPumpkin, () -> d.noPumpkin = !d.noPumpkin);
            toggle(x, 82, "Zasięg bicia", d.range, () -> d.range = !d.range);
            toggle(r, 82, "Zbroja przeciwnika", d.enemyArmor, () -> d.enemyArmor = !d.enemyArmor);
            toggle(x, 104, "Czerwony na celu", d.targetColor, () -> d.targetColor = !d.targetColor);
            button(r, 104, 152, "Kolor celownika: " + More.CROSS_NAMES[d.crossColor], () -> {
                d.crossColor = (d.crossColor + 1) % More.CROSS_COLORS.length;
                clearAndInit();
            });
            toggle(x, 126, "Waypointy w świecie", d.beacons, () -> d.beacons = !d.beacons);
        } else if (tab == 6) {
            int r = x + 156;
            button(x, 38, 152, "Peleryna: " + (d.cape.isEmpty() ? "brak" : d.cape.replace(".png", "")),
                    () -> { d.cape = Capes.next(d.cape); clearAndInit(); });
            button(r, 38, 152, "Folder peleryn", () -> {
                Capes.reload();
                net.minecraft.util.Util.getOperatingSystem().open(Capes.folder().toUri());
            });
            button(x, 60, 152, "Skrzydła: " + Wings.NAMES[d.wingStyle],
                    () -> { d.wingStyle = (d.wingStyle + 1) % Wings.NAMES.length; clearAndInit(); });
            button(r, 60, 152, "Kolor: " + Wings.COLOR_NAMES[d.wingColor],
                    () -> { d.wingColor = (d.wingColor + 1) % Wings.COLOR_NAMES.length; clearAndInit(); });
            for (int i = 0; i < 3; i++) {
                int slot = i;
                button(x, 86 + i * 22, 152, "Profil: " + Profiles.NAMES[i], () -> { Profiles.load(slot); clearAndInit(); });
                button(r, 86 + i * 22, 152, "Zapisz jako " + Profiles.NAMES[i], () -> Profiles.store(slot));
            }
            toggle(x, 156, "Wszystko OFF", d.allOff, Profiles::toggleAll);
            toggle(r, 156, "Oszczędzaj FPS", d.saver, Profiles::toggleSaver);
        } else if (tab == 5) {
            int y = 38;
            for (String message : More.chat) {
                String label = textRenderer.trimToWidth(message, 296);
                button(x, y, 308, label, () -> client.keyboard.setClipboard(message));
                y += 22;
            }
        } else {
            int r = x + 156;
            toggle(x, 38, "Zbroja", d.armor, () -> d.armor = !d.armor);
            toggle(x, 60, "Waypointy", d.waypoints, () -> d.waypoints = !d.waypoints);
            toggle(x, 82, "Współrzędne", d.coords, () -> d.coords = !d.coords);
            toggle(x, 126, "Czas mikstur", d.potions, () -> d.potions = !d.potions);
            toggle(x, 148, "Cisza: mało życia", d.lowMute, () -> d.lowMute = !d.lowMute);
            toggle(x, 170, "Dźwięk pod wodą", d.underwater, () -> d.underwater = !d.underwater);
            toggle(r, 38, "Bez deszczu", d.noRain, () -> d.noRain = !d.noRain);
            String[] times = {"serwera", "dzień", "zachód", "noc"};
            button(r, 60, 152, "Pora: " + times[d.time], () -> { d.time = (d.time + 1) % 4; clearAndInit(); });
            String[] crosshairs = {"zwykły", "krzyżyk", "kropka", "kółko", "X", "kwadrat", "T", "przerwa", "romb"};
            button(r, 82, 152, "Celownik: " + crosshairs[d.crosshair], () -> { d.crosshair = (d.crosshair + 1) % 9; clearAndInit(); });
            toggle(r, 104, "Combo", d.combo, () -> d.combo = !d.combo);
            toggle(r, 126, "Zasięg ciosu", d.reach, () -> d.reach = !d.reach);
            toggle(r, 148, "Życie moba", d.mobHealth, () -> d.mobHealth = !d.mobHealth);
        }
    }

    private void toggle(int x, int y, String label, boolean on, Runnable change) {
        button(x, y, 152, label + ": " + (on ? "wł." : "wył."), () -> { change.run(); clearAndInit(); });
    }

    private ButtonWidget button(int x, int y, int w, String label, Runnable action) {
        return addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> action.run()).dimensions(x, y, w, 20).build());
    }

    private void field(int x, int y, int w, String hint, String value, Consumer<String> change) {
        var f = new TextFieldWidget(textRenderer, x, y, w, 20, Text.literal(hint));
        f.setMaxLength(200);
        f.setText(value);
        f.setPlaceholder(Text.literal(hint));
        f.setChangedListener(change);
        addDrawableChild(f);
    }

    @Override
    public void removed() { Extras.data.save(); }

    @Override
    public boolean shouldPause() { return false; }
}
