package pl.muzyka;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;
import java.io.InputStream;
import java.nio.file.*;
import java.util.*;

/** Peleryny tylko dla gracza: gotowe wzory i własne pliki PNG (64x32). */
public class Capes {
    private static final String[] BUILT_IN = {"Tęcza", "Galaktyka", "Ogień", "Lód"};
    private static final Map<String, Optional<AssetInfo.TextureAssetInfo>> loaded = new HashMap<>();
    private static int counter;

    static Path folder() {
        Path dir = Config.dir.resolve("peleryny");
        try { Files.createDirectories(dir); } catch (Exception ignored) {}
        return dir;
    }

    static String next(String current) {
        List<String> all = new ArrayList<>();
        all.add("");
        all.addAll(Arrays.asList(BUILT_IN));
        try (var files = Files.list(folder())) {
            files.map(f -> f.getFileName().toString()).filter(n -> n.toLowerCase().endsWith(".png")).sorted().forEach(all::add);
        } catch (Exception ignored) {}
        return all.get((all.indexOf(current) + 1) % all.size());
    }

    static void reload() { loaded.clear(); }

    public static AssetInfo.TextureAssetInfo current() {
        if (Extras.data == null || Extras.data.cape.isEmpty()) return null;
        return loaded.computeIfAbsent(Extras.data.cape, Capes::load).orElse(null);
    }

    private static Optional<AssetInfo.TextureAssetInfo> load(String name) {
        try {
            NativeImage image;
            int style = Arrays.asList(BUILT_IN).indexOf(name);
            if (style >= 0) image = paint(style);
            else try (InputStream in = Files.newInputStream(folder().resolve(name))) {
                image = NativeImage.read(in);
            }
            Identifier id = Identifier.of("muzyka", "capes/" + counter++);
            MinecraftClient.getInstance().getTextureManager()
                    .registerTexture(id, new NativeImageBackedTexture(() -> name, image));
            return Optional.of(new AssetInfo.TextureAssetInfo(id, id));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private static NativeImage paint(int style) {
        NativeImage image = new NativeImage(64, 32, true);
        Random random = new Random(7);
        for (int x = 0; x < 64; x++)
            for (int y = 0; y < 32; y++) {
                float t = y / 17f;
                int rgb = switch (style) {
                    case 0 -> java.awt.Color.HSBtoRGB(t, 0.8f, 1f);
                    case 1 -> random.nextInt(18) == 0 ? 0xFFFFFF : java.awt.Color.HSBtoRGB(0.7f + t * 0.15f, 0.8f, 0.45f);
                    case 2 -> java.awt.Color.HSBtoRGB(0.14f - t * 0.13f + random.nextFloat() * 0.03f, 0.95f, 1f);
                    default -> java.awt.Color.HSBtoRGB(0.55f, t * 0.8f, 1f);
                };
                image.setColorArgb(x, y, 0xFF000000 | (rgb & 0xFFFFFF));
            }
        return image;
    }
}
