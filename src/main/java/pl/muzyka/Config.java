package pl.muzyka;

import com.google.gson.Gson;
import java.nio.file.*;

public class Config {
    public String link = "", title = "";
    public int font = 0, color = 0, position = 0, volume = 70;
    public float size = 1.5f, tempo = 1.0f, offset = 0f, typing = 30f;
    public boolean background = true, shadow = true, lyrics = true, inWorld = true, words = true;
    public int sky = 0;
    public int ver = 0;
    public boolean notes = true, sparks = true;
    public float life = 5f;
    public float distance = 8f;
    public boolean spotify = false;
    public int video = 0;
    public float videoDistance = 1f;
    public String clientId = "";
    public int swing = 0, breakFx = 0;
    public boolean equalizer = true;
    public int lang = 0, anim = 0;
    public boolean translate = false;
    public boolean finale = true, floor = true;
    public float videoSize = 0.3f, videoX = 0.8f, videoY = 0.25f;
    public float gap = 1f;

    public boolean follow = true, aurora = true, shooting = true;
    public int trail = 0;
    public boolean fps = true, smallText = true, songTitle = false;
    public float hudSize = 0.8f;
    public float fpsX = 0.5f, fpsY = 0.02f, textX = 0.5f, textY = 0.07f, titleX = 0.5f, titleY = 0.12f;
    public String[] presets = new String[3];

    static Path dir;

    private static final java.util.Set<String> NOT_IN_PRESET = java.util.Set.of("lang", "clientId", "spotify", "link", "title", "volume", "presets", "ver");

    static final String[] THEMES = {"Zachód (jak na TikToku)", "Galaktyka", "Zorza", "Cukierek", "Neon"};
    public int theme = 0;

    /** Ustawia naraz niebo, kolor, czcionkę i efekty. */
    void applyTheme() {
        int[][] t = { // niebo, kolor, czcionka
                {10, 7, 0}, {11, 4, 3}, {12, 2, 2}, {13, 4, 5}, {9, 6, 4}};
        sky = t[theme][0];
        color = t[theme][1];
        font = t[theme][2];
        aurora = theme == 1 || theme == 2 || theme == 4;
        shooting = theme == 1 || theme == 2;
        sparks = theme != 0;
        notes = true;
        inWorld = true;
        words = true;
        save();
    }

    void savePreset(int slot) {
        var json = new Gson().toJsonTree(this).getAsJsonObject();
        NOT_IN_PRESET.forEach(json::remove);
        presets[slot] = json.toString();
        save();
    }

    void loadPreset(int slot) {
        if (presets[slot] == null) return;
        try {
            Config saved = new Gson().fromJson(presets[slot], Config.class);
            for (var field : Config.class.getFields())
                if (!NOT_IN_PRESET.contains(field.getName())) field.set(this, field.get(saved));
            save();
        } catch (Exception ignored) {}
    }

    static Config load() {
        try {
            Config c = new Gson().fromJson(Files.readString(dir.resolve("config.json")), Config.class);
            if (c != null) return c.upgrade();
        } catch (Exception ignored) {}
        return new Config().upgrade();
    }

    /** Jednorazowo ustawia tęczę, zachód i latające słowa. */
    private Config upgrade() {
        if (ver < 2) { color = 6; sky = 10; inWorld = true; words = true; ver = 2; }
        if (ver < 3) { font = 0; typing = 20; sky = 10; sparks = true; ver = 3; }
        if (ver < 4) { position = 1; ver = 4; }
        if (ver < 5) { follow = false; distance = 8; ver = 5; }
        if (presets == null || presets.length != 3) presets = new String[3];
        return this;
    }

    void save() {
        try { Files.writeString(dir.resolve("config.json"), new Gson().toJson(this)); }
        catch (Exception ignored) {}
    }
}
