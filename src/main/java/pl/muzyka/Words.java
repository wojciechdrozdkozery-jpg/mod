package pl.muzyka;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.Text;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import pl.muzyka.mixin.DisplayInvoker;
import pl.muzyka.mixin.TextInvoker;
import java.util.*;

/** Pojedyncze słowa 3D, które pojawiają się przed graczem i zostają w świecie. */
public class Words {
    private static final int LAYERS = 6; // przód i warstwy boku dające efekt 3D
    private static final List<Word> words = new ArrayList<>();
    private static final Random random = new Random();
    private static List<Lyrics.Line> song = List.of();
    private static double lastBorn = -1;
    private static int nextId = -800000;
    private static int counter = 0;

    private static class Word {
        final List<DisplayEntity.TextDisplayEntity> layers = new ArrayList<>();
        String text;
        double born;
        Vec3d center, origin;
        float yaw, turn, roll, scale;
        double side, up, distance, halfWidth, halfHeight;
        int number;
    }

    static void tick(MinecraftClient client) {
        var c = Mod.config;
        double pos = Player.position();
        boolean on = c.inWorld && c.words && c.lyrics && pos >= 0 && client.world != null && client.player != null;
        double time = pos + c.offset;
        if (!on || song != Lyrics.lines || time < lastBorn - 1) {
            words.forEach(w -> remove(client, w));
            words.clear();
            song = Lyrics.lines;
            lastBorn = -1;
            if (!on) return;
        }

        words.removeIf(w -> {
            boolean dead = time - w.born > c.life || w.layers.get(0).getEntityWorld() != client.world
                    || (!c.follow && client.player.getEyePos().distanceTo(w.center) < 1.2);
            if (dead) remove(client, w);
            return dead;
        });

        for (int i = 0; i < song.size() && song.get(i).time() <= time; i++) {
            var line = song.get(i);
            if (line.text().isBlank()) continue;
            double end = i + 1 < song.size() ? song.get(i + 1).time() : line.time() + 5;
            String[] parts = line.text().trim().split("\\s+");
            double length = Math.min(end - line.time(), 8);
            double step = Math.max(0.25, Math.min(0.9, length * 0.75 / parts.length)) * c.gap;
            step = Math.min(step, (end - line.time()) * 0.85 / parts.length);
            for (int k = 0; k < parts.length; k++) {
                double born = line.time() + k * step;
                if (born > time || born <= lastBorn) continue;
                lastBorn = born;
                if (time - born < 0.6) spawn(client, parts[k], born);
            }
        }

        for (Word w : words) update(client, w, time - w.born);
    }

    private static void remove(MinecraftClient client, Word w) {
        for (var e : w.layers)
            if (client.world != null && e.getEntityWorld() == client.world)
                client.world.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);
    }

    private static Vec3d point(Vec3d origin, float yaw, double side, double up, double distance) {
        Vec3d forward = Vec3d.fromPolar(0, yaw);
        Vec3d right = new Vec3d(-forward.z, 0, forward.x);
        return origin.add(forward.multiply(distance)).add(right.multiply(side)).add(0, up, 0);
    }

    /** 1 gdy nic nie zasłania, mniej gdy trzeba przysunąć słowo przed ścianę. */
    private static double free(MinecraftClient client, Word w, Vec3d origin, float yaw) {
        double best = 1;
        double[][] samples = {{0, 0}, {-1, 0}, {1, 0}, {0, 1}, {0, -1}};
        for (double[] s : samples) {
            Vec3d target = point(origin, yaw, w.side + s[0] * w.halfWidth, w.up + s[1] * w.halfHeight, w.distance);
            var hit = client.world.raycast(new RaycastContext(origin, target,
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, client.player));
            if (hit.getType() != HitResult.Type.MISS) {
                double length = origin.distanceTo(target);
                double allowed = (origin.distanceTo(hit.getPos()) - 0.7) / length;
                best = Math.min(best, Math.max(0.12, allowed));
            }
        }
        return best;
    }

    private static void spawn(MinecraftClient client, String text, double born) {
        var player = client.player;
        var c = Mod.config;
        Word w = new Word();
        w.text = text;
        w.born = born;
        w.number = counter++;
        w.origin = player.getEyePos();
        w.yaw = player.getYaw();
        w.distance = c.distance + (random.nextDouble() - 0.5) * 1.5;
        w.scale = (float) (c.size * (2.0 + random.nextDouble() * 1.8));
        int pixels = client.textRenderer.getWidth(Text.literal(text).setStyle(Mod.style().withBold(true)));
        double maxWidth = w.distance * 0.9;
        if (pixels * 0.025 * w.scale > maxWidth) w.scale = (float) (maxWidth / (pixels * 0.025));
        w.halfWidth = pixels * 0.0125 * w.scale;
        w.halfHeight = 0.125 * w.scale;
        w.turn = (random.nextFloat() - 0.5f) * 0.5f;
        w.roll = (random.nextFloat() - 0.5f) * 0.3f;

        // szukamy miejsca, które nie zachodzi na inne słowa
        double base = c.position == 0 ? -0.5 : c.position == 2 ? 2.2 : 0.8;
        double bestScore = -1e9, side = 0, up = base;
        for (int attempt = 0; attempt < 25; attempt++) {
            double s = (random.nextDouble() - 0.5) * w.distance * 0.9;
            double u = base + (random.nextDouble() - 0.4) * w.distance * 0.45;
            Vec3d candidate = point(w.origin, w.yaw, s, u, w.distance).subtract(w.origin).normalize();
            double score = 10;
            for (Word other : words) {
                Vec3d there = other.center.subtract(w.origin);
                double d = there.length();
                there = there.normalize();
                double flat = Math.abs(Math.atan2(candidate.z, candidate.x) - Math.atan2(there.z, there.x));
                if (flat > Math.PI) flat = 2 * Math.PI - flat;
                double x = flat - w.halfWidth / w.distance - other.halfWidth / d;
                double y = Math.abs(candidate.y - there.y) - w.halfHeight / w.distance - other.halfHeight / d;
                score = Math.min(score, Math.max(x, y));
            }
            if (score > bestScore) {
                bestScore = score;
                side = s;
                up = u;
            }
            if (score > 0.02) break;
        }
        w.side = side;
        w.up = up;
        double f = free(client, w, w.origin, w.yaw);
        w.center = point(w.origin, w.yaw, side * f, up * f, w.distance * f);

        for (int i = 0; i < (Extras.data.saver ? 1 : LAYERS); i++) {
            var e = new DisplayEntity.TextDisplayEntity(EntityType.TEXT_DISPLAY, client.world);
            e.setId(nextId--);
            e.setPosition(w.center.x, w.center.y, w.center.z);
            var display = (DisplayInvoker) (Object) e;
            display.muzyka$billboard(DisplayEntity.BillboardMode.FIXED);
            display.muzyka$brightness(Brightness.FULL);
            display.muzyka$range(3f);
            var t = (TextInvoker) (Object) e;
            t.muzyka$background(0);
            t.muzyka$flags((byte) 0);
            w.layers.add(e);
        }
        update(client, w, 0);
        for (var e : w.layers) client.world.addEntity(e);
        words.add(w);
        if (c.notes)
            client.world.addParticleClient(ParticleTypes.NOTE, w.center.x, w.center.y + w.halfHeight * f + 0.5,
                    w.center.z, random.nextDouble(), 0, 0);
    }

    private static void update(MinecraftClient client, Word w, double age) {
        var c = Mod.config;
        Vec3d origin = c.follow ? client.player.getEyePos() : w.origin;
        float yaw = c.follow ? client.player.getYaw() : w.yaw;
        double f;
        if (c.follow) {
            f = free(client, w, origin, yaw);
            w.center = point(origin, yaw, w.side * f, w.up * f, w.distance * f);
        } else {
            f = w.center.distanceTo(origin) / Math.sqrt(w.side * w.side + w.up * w.up + w.distance * w.distance);
        }

        // wyskoczenie, a na końcu zmniejszanie
        double t = Math.min(age / 0.2, 1) - 1;
        double pop = Math.max(0.2, 1 + 2.7 * t * t * t + 1.7 * t * t);
        double left = Math.max(0, Math.min((c.life - age) / 0.35, 1));
        // wejście słowa: spadanie, wyjście z ziemi, wir albo przybliżenie
        double in = Math.min(age / 0.5, 1);
        double ease = 1 - Math.pow(1 - in, 3);
        float lift = 0, spin = 0;
        if (c.anim == 1) { lift = (float) ((1 - ease) * 4); pop = 1; }
        if (c.anim == 2) { lift = (float) (-(1 - ease) * 2.5); pop = Math.max(0.2, ease); }
        if (c.anim == 3) { spin = (float) ((1 - ease) * Math.PI * 2); pop = Math.max(0.2, ease); }
        if (c.anim == 4) pop = 1 + (1 - ease) * 2.5;
        if (c.anim == 5) pop = Math.max(0.2, 1 - Math.exp(-age * 9) * Math.cos(age * 22));
        if (c.anim == 6) lift = (float) (Math.sin(age * 4 + w.number * 0.8) * 0.3);
        float scale = (float) (w.scale * f * pop * (0.3 + 0.7 * left));

        int rgb = Mod.color();
        if (Mod.COLORS[c.color] == -1) {
            float hue = (System.currentTimeMillis() % 4000) / 4000f + w.number * 0.09f;
            rgb = java.awt.Color.HSBtoRGB(hue, 0.75f, 1f) & 0xFFFFFF;
        }
        int dark = (rgb >> 2) & 0x3F3F3F;
        var rotation = new Quaternionf()
                .rotateY((float) Math.toRadians(-(yaw + 180)) + w.turn + spin)
                .rotateZ(w.roll);
        float drift = (float) (age * 0.06);

        for (int i = 0; i < w.layers.size(); i++) {
            var e = w.layers.get(i);
            e.setPosition(w.center.x, w.center.y, w.center.z);
            // środek słowa w punkcie, kolejne warstwy w tył, w prawo i w dół
            var offset = new Vector3f(0.008f * scale * i, -0.125f * scale - 0.007f * scale * i, -0.015f * scale * i)
                    .rotate(rotation).add(0, drift + lift, 0);
            // płynne przejście między tickami zamiast 20 skoków na sekundę
            ((DisplayInvoker) (Object) e).muzyka$duration(1);
            ((DisplayInvoker) (Object) e).muzyka$start(0);
            ((DisplayInvoker) (Object) e).muzyka$transform(
                    new AffineTransformation(offset, rotation, new Vector3f(scale, scale, scale), null));
            ((TextInvoker) (Object) e).muzyka$text(Text.literal(w.text)
                    .setStyle(Mod.style().withBold(true).withColor(i == 0 ? rgb : dark)));
        }
    }
}
