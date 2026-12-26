package pl.muzyka;

public class SkyColor {
    public static int apply(int original) {
        if (Mod.config == null || Mod.config.sky == 0) return original;
        int rgb = Mod.SKY[Mod.config.sky];
        if (rgb == -1) rgb = java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 10000) / 10000f, 0.6f, 1f);
        return 0xFF000000 | rgb;
    }
}
