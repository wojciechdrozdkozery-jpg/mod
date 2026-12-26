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
    public float gap = 1f;

    static Path dir;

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
        return this;
    }

    void save() {
        try { Files.writeString(dir.resolve("config.json"), new Gson().toJson(this)); }
        catch (Exception ignored) {}
    }
}
