package pl.muzyka;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.*;
import java.util.*;

public class Data {
    public static class Point { String name, dim; int x, y, z; }
    List<Point> points = new ArrayList<>();
    String[] binds = {"", "", "", "", "", "", "", "", "", ""};
    boolean potions = true, combo = true, reach = true, mobHealth = true, lowMute, underwater, noRain;
    int crosshair, time, seen, bass, crossColor;
    String lang = "pl", cape = "", backup = "", saverBackup = "";
    String[] profiles = new String[3];
    boolean allOff, saver;
    int wingStyle, wingColor, oldView;
    boolean noShake, targetColor = true, range = true, enemyArmor = true, noPumpkin, beacons = true;
    String[] notes = {"", "", "", "", ""};
    boolean armor = true, waypoints = true, coords = true, wings = false;

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("dodatki.json"); }

    static Data load() {
        try {
            Data d = new Gson().fromJson(Files.readString(file()), Data.class);
            if (d != null) {
                d.binds = Arrays.copyOf(d.binds, 10);
                for (int i = 0; i < 10; i++) if (d.binds[i] == null) d.binds[i] = "";
                return d;
            }
        } catch (Exception ignored) {}
        return new Data();
    }

    void save() {
        try { Files.writeString(file(), new Gson().toJson(this)); } catch (Exception ignored) {}
    }
}
