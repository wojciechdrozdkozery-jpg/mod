package pl.muzyka;

import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.world.World;
import net.minecraft.world.attribute.EnvironmentAttribute;

public class SkyColor {
    public static int apply(EnvironmentAttribute<?> attribute, int original) {
        var client = MinecraftClient.getInstance();
        if (Mod.config == null || Mod.config.sky == 0 || client.world == null
                || client.world.getRegistryKey() != World.OVERWORLD) return original;
        var id = Registries.ENVIRONMENTAL_ATTRIBUTE.getId(attribute);
        if (id == null) return original;
        int part = switch (id.getPath()) {
            case "visual/sky_color" -> 0;
            case "visual/fog_color" -> 1;
            case "visual/cloud_color" -> 2;
            case "visual/sunrise_sunset_color" -> 3;
            default -> -1;
        };
        if (part < 0) return original;

        int choice = Mod.SKY[Mod.config.sky];
        int rgb;
        if (choice == -2) { // zachód słońca
            rgb = new int[]{0x5A4A9C, 0xFF8A4C, 0xFF9EB0, 0xFF6A3C}[part];
        } else {
            if (choice == -1) choice = java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 10000) / 10000f, 0.6f, 1f) & 0xFFFFFF;
            // horyzont i chmury trochę jaśniejsze od nieba
            rgb = part == 0 || part == 3 ? choice : lighten(choice, part == 1 ? 0.25f : 0.5f);
        }
        int alpha = part == 3 ? 0xB0000000 : original & 0xFF000000;
        return alpha | rgb;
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
