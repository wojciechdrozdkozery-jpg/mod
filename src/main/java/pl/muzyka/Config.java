package pl.muzyka;

import com.google.gson.Gson;
import java.nio.file.*;

public class Config {
    public String link = "", title = "";
    public int font = 0, color = 0, position = 0, volume = 70;
    public float size = 1.5f, tempo = 1.0f, offset = 0f, typing = 30f;
    public boolean background = true, shadow = true, lyrics = true, inWorld = true, words = true;
    public int sky = 0;

    static Path dir;

    static Config load() {
        try {
            Config c = new Gson().fromJson(Files.readString(dir.resolve("config.json")), Config.class);
            if (c != null) return c;
        } catch (Exception ignored) {}
        return new Config();
    }

    void save() {
        try { Files.writeString(dir.resolve("config.json"), new Gson().toJson(this)); }
        catch (Exception ignored) {}
    }
}
