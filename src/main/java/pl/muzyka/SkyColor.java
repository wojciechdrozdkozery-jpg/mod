package pl.muzyka;

import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.world.World;
import net.minecraft.world.attribute.EnvironmentAttribute;

public class SkyColor {
    /** Zwraca nową wartość atrybutu nieba albo tę samą, gdy nic nie zmieniamy. */
    public static Object apply(EnvironmentAttribute<?> attribute, Object original) {
        var client = MinecraftClient.getInstance();
        if (Mod.config == null || Mod.config.sky == 0 || client.world == null
                || client.world.getRegistryKey() != World.OVERWORLD) return original;
        var id = Registries.ENVIRONMENTAL_ATTRIBUTE.getId(attribute);
        if (id == null) return original;
        int choice = Mod.SKY[Mod.config.sky];

        if (id.getPath().equals("visual/star_brightness") && original instanceof Float stars) {
            float wanted = switch (choice) { case -3 -> 1f; case -4 -> 0.8f; case -2 -> 0.35f; case -5 -> 0.25f; default -> 0f; };
            return Math.max(stars, wanted);
        }
        int part = switch (id.getPath()) {
            case "visual/sky_color" -> 0;
            case "visual/fog_color" -> 1;
            case "visual/cloud_color" -> 2;
            case "visual/sunrise_sunset_color" -> 3;
            default -> -1;
        };
        if (part < 0 || !(original instanceof Integer color)) return original;

        // powolne "oddychanie" kolorów, 0..1
        float wave = (float) (Math.sin(System.currentTimeMillis() / 3000.0) + 1) / 2;
        int rgb;
        if (choice <= -2) {
            // dla każdego nieba: góra, horyzont, chmury, łuna; dwa warianty, między którymi płynnie przechodzi
            int[][] a = switch (choice) {
                case -2 -> new int[][]{{0x3B3486, 0xFF7A45, 0xFF8FB1, 0xFF5E3A}, {0x6A4C9C, 0xFFA25C, 0xFFC2A1, 0xFF8A3C}};
                case -3 -> new int[][]{{0x0B0630, 0x3A1C6E, 0x6B3FA0, 0x8E2DE2}, {0x140A45, 0x5B1F7A, 0x9A4DB8, 0xC033C0}};
                case -4 -> new int[][]{{0x04142E, 0x0F8F6E, 0x3FE0A5, 0x20FFB0}, {0x10083A, 0x2A5FA8, 0x8A6BE8, 0x9040FF}};
                default -> new int[][]{{0x6FA8FF, 0xFFA8D8, 0xFFD6EC, 0xFF77C8}, {0xA98BFF, 0xFFC1E3, 0xFFFFFF, 0xFFA0E0}};
            };
            rgb = mix(a[0][part], a[1][part], wave);
        } else {
            if (choice == -1) choice = java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 10000) / 10000f, 0.6f, 1f) & 0xFFFFFF;
            rgb = part == 0 || part == 3 ? choice : lighten(choice, part == 1 ? 0.25f : 0.5f);
        }
        int alpha = part == 3 ? 0xB0000000 : color & 0xFF000000;
        return alpha | rgb;
    }

    private static int mix(int from, int to, float amount) {
        int out = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int f = (from >> shift) & 255, t = (to >> shift) & 255;
            out |= (int) (f + (t - f) * amount) << shift;
        }
        return out;
    }

    private static int lighten(int rgb, float amount) {
        int out = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int v = (rgb >> shift) & 255;
            out |= (int) (v + (255 - v) * amount) << shift;
        }
        return out;
    }
}
