package pl.muzyka;

import com.google.gson.*;
import net.minecraft.client.MinecraftClient;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Set;

/** Profile, „wyłącz wszystko” i oszczędzanie FPS. */
public class Profiles {
    static final String[] NAMES = {"PvP", "Budowanie", "Chill"};
    private static final Set<String> KEEP = Set.of("lang", "clientId", "spotify", "link", "title", "volume", "presets", "ver",
            "points", "binds", "notes", "seen", "profiles", "backup", "saverBackup", "allOff", "saver", "oldView");
    private static final String[] COMBAT = {"combo", "reach", "mobHealth", "range", "enemyArmor"};
    private static final String[] EFFECTS = {"aurora", "shooting", "sparks", "floor", "finale", "equalizer", "notes"};

    private static JsonObject read(Object source) {
        JsonObject json = new Gson().toJsonTree(source).getAsJsonObject();
        KEEP.forEach(json::remove);
        return json;
    }

    private static String snapshot() {
        JsonObject all = new JsonObject();
        all.add("c", read(Mod.config));
        all.add("d", read(Extras.data));
        return all.toString();
    }

    private static void write(Object target, JsonObject json) throws Exception {
        for (var entry : json.entrySet()) {
            Field field = target.getClass().getDeclaredField(entry.getKey());
            if (Modifier.isStatic(field.getModifiers())) continue;
            field.setAccessible(true);
            field.set(target, new Gson().fromJson(entry.getValue(), field.getGenericType()));
        }
    }

    private static void apply(String saved) {
        try {
            JsonObject all = JsonParser.parseString(saved).getAsJsonObject();
            write(Mod.config, all.getAsJsonObject("c"));
            write(Extras.data, all.getAsJsonObject("d"));
        } catch (Exception ignored) {}
    }

    private static void set(Object target, String[] names, boolean value) {
        JsonObject json = new JsonObject();
        for (String name : names) json.addProperty(name, value);
        try { write(target, json); } catch (Exception ignored) {}
    }

    static void store(int slot) {
        Extras.data.profiles[slot] = snapshot();
        save();
    }

    static void load(int slot) {
        if (Extras.data.profiles[slot] != null) apply(Extras.data.profiles[slot]);
        else { // gotowe ustawienia, dopóki nie zapiszesz własnych
            set(Extras.data, COMBAT, slot == 0);
            set(Mod.config, EFFECTS, slot == 2);
            Mod.config.lyrics = slot != 0;
            Extras.data.coords = Extras.data.waypoints = Extras.data.beacons = slot != 2;
            Extras.data.armor = Extras.data.potions = slot == 0;
        }
        save();
    }

    static void toggleAll() {
        Data d = Extras.data;
        if (d.allOff) apply(d.backup);
        else {
            d.backup = snapshot();
            set(d, COMBAT, false);
            set(d, new String[]{"armor", "waypoints", "coords", "potions", "beacons"}, false);
            set(Mod.config, EFFECTS, false);
            set(Mod.config, new String[]{"lyrics", "fps", "smallText", "songTitle"}, false);
            Mod.config.sky = Mod.config.trail = Mod.config.breakFx = Mod.config.swing = 0;
            d.wingStyle = d.crosshair = 0;
            d.cape = "";
        }
        d.allOff = !d.allOff;
        save();
    }

    static void toggleSaver() {
        Data d = Extras.data;
        var options = MinecraftClient.getInstance().options;
        if (d.saver) {
            apply(d.saverBackup);
            options.getViewDistance().setValue(d.oldView);
            options.getEntityShadows().setValue(true);
        } else {
            d.saverBackup = snapshot();
            d.oldView = options.getViewDistance().getValue();
            options.getViewDistance().setValue(Math.min(d.oldView, 8));
            options.getEntityShadows().setValue(false);
            set(Mod.config, EFFECTS, false);
            Mod.config.trail = Mod.config.breakFx = 0;
            d.wingStyle = 0;
        }
        d.saver = !d.saver;
        options.write();
        save();
    }

    private static void save() {
        Mod.config.save();
        Extras.data.save();
    }
}
