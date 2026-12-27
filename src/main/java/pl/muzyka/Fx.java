package pl.muzyka;

import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.type.FireworkExplosionComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import pl.muzyka.mixin.DisplayInvoker;
import pl.muzyka.mixin.TextInvoker;
import java.util.*;

/** Finał piosenki (fajerwerki i tytuł) oraz neonowa droga pod nogami. */
public class Fx {
    private static final Map<BlockPos, Tile> tiles = new HashMap<>();
    private static final Random random = new Random();
    private static DisplayEntity.TextDisplayEntity banner;
    private static String bannerText = "", finished = "";
    private static int finaleAge = -1;
    private static int nextId = -700000;

    private record Tile(DisplayEntity.TextDisplayEntity entity, long born, float hue) {}

    static void tick(MinecraftClient client) {
        if (client.world == null || client.player == null) {
            tiles.clear();
            banner = null;
            finaleAge = -1;
            return;
        }
        if (client.isPaused()) return;
        floor(client);

        double pos = Player.position(), length = Lyrics.duration;
        if (pos >= 0 && length > 20 && pos < length - 10) finished = "";
        if (Mod.config.finale && pos >= 0 && length > 20 && pos > length - 7 && !finished.equals(Lyrics.title)) {
            finished = Lyrics.title;
            finale(Lyrics.title);
        }
        if (finaleAge >= 0) show(client);
    }

    static void finale(String title) {
        removeBanner(MinecraftClient.getInstance());
        bannerText = title.isBlank() ? "♫ ♫ ♫" : title.length() > 40 ? title.substring(0, 40) + "…" : title;
        finaleAge = 0;
    }

    private static void removeBanner(MinecraftClient client) {
        if (banner != null && client.world != null && banner.getEntityWorld() == client.world)
            client.world.removeEntity(banner.getId(), Entity.RemovalReason.DISCARDED);
        banner = null;
    }

    private static DisplayEntity.TextDisplayEntity create(MinecraftClient client, Vec3d at,
            DisplayEntity.BillboardMode mode) {
        var e = new DisplayEntity.TextDisplayEntity(EntityType.TEXT_DISPLAY, client.world);
        e.setId(nextId--);
        e.setPosition(at.x, at.y, at.z);
        var display = (DisplayInvoker) (Object) e;
        display.muzyka$billboard(mode);
        display.muzyka$brightness(Brightness.FULL);
        return e;
    }

    private static void show(MinecraftClient client) {
        var p = client.player;
        Vec3d forward = Vec3d.fromPolar(0, p.getYaw());
        Vec3d at = new Vec3d(p.getX(), p.getEyeY() + 2.5, p.getZ()).add(forward.multiply(9));
        boolean create = banner == null || banner.getEntityWorld() != client.world;
        if (create) banner = create(client, at, DisplayEntity.BillboardMode.CENTER);
        banner.setPosition(at.x, at.y, at.z);
        double t = Math.min(finaleAge / 15.0, 1) - 1;
        int px = client.textRenderer.getWidth(Text.literal(bannerText).setStyle(Mod.style()));
        float scale = (float) (Math.min(5, 10 / (Math.max(1, px) * 0.025)) * Math.max(0.1, 1 + 2.7 * t * t * t + 1.7 * t * t));
        ((DisplayInvoker) (Object) banner).muzyka$transform(
                new AffineTransformation(null, null, new Vector3f(scale, scale, scale), null));
        var text = (TextInvoker) (Object) banner;
        int rgb = java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 2000) / 2000f, 0.7f, 1f) & 0xFFFFFF;
        text.muzyka$background(0);
        text.muzyka$flags((byte) 1);
        text.muzyka$text(Text.literal(bannerText).setStyle(Mod.style().withColor(rgb)));
        if (create) client.world.addEntity(banner);

        if (finaleAge % 5 == 0) {
            Vec3d side = new Vec3d(-forward.z, 0, forward.x).multiply((random.nextDouble() - 0.5) * 24);
            Vec3d boom = new Vec3d(p.getX(), p.getY() + 9 + random.nextDouble() * 8, p.getZ())
                    .add(forward.multiply(16)).add(side);
            var shapes = FireworkExplosionComponent.Type.values();
            int color = java.awt.Color.HSBtoRGB(random.nextFloat(), 0.8f, 1f) & 0xFFFFFF;
            client.world.addFireworkParticle(boom.x, boom.y, boom.z, 0, 0, 0, List.of(new FireworkExplosionComponent(
                    shapes[random.nextInt(shapes.length)], IntList.of(color), IntList.of(0xFFFFFF), true, true)));
        }
        if (++finaleAge > 140) {
            removeBanner(client);
            finaleAge = -1;
        }
    }

    private static void floor(MinecraftClient client) {
        var p = client.player;
        long now = System.currentTimeMillis();
        if (Mod.config.floor && p.isOnGround()) {
            BlockPos here = BlockPos.ofFloored(p.getX(), p.getY() - 0.05, p.getZ());
            Tile old = tiles.get(here);
            if (old == null || old.entity().getEntityWorld() != client.world) {
                var e = create(client, new Vec3d(here.getX() + 0.5, p.getY() + 0.02, here.getZ() + 0.5),
                        DisplayEntity.BillboardMode.FIXED);
                ((TextInvoker) (Object) e).muzyka$text(Text.literal(" "));
                ((DisplayInvoker) (Object) e).muzyka$transform(new AffineTransformation(new Vector3f(0, 0, 0.475f),
                        new Quaternionf().rotateX((float) -Math.PI / 2), new Vector3f(7.6f, 3.8f, 1), null));
                client.world.addEntity(e);
                tiles.put(here, new Tile(e, now, (now % 3000) / 3000f));
            } else {
                tiles.put(here, new Tile(old.entity(), now, old.hue()));
            }
        }
        float beat = Player.position() >= 0 ? Math.min(1, Player.level) : 0.4f;
        var all = tiles.values().iterator();
        while (all.hasNext()) {
            Tile tile = all.next();
            double left = 1 - (now - tile.born()) / 2500.0;
            var e = tile.entity();
            if (left <= 0 || !Mod.config.floor || e.getEntityWorld() != client.world) {
                if (e.getEntityWorld() == client.world)
                    client.world.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);
                all.remove();
                continue;
            }
            int alpha = (int) (left * (80 + 150 * beat));
            int rgb = java.awt.Color.HSBtoRGB(tile.hue() + (now % 4000) / 4000f, 0.85f, 1f) & 0xFFFFFF;
            ((TextInvoker) (Object) e).muzyka$background(alpha << 24 | rgb);
        }
    }
}
