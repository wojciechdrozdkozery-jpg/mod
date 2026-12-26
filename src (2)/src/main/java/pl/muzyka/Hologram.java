package pl.muzyka;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.util.math.AffineTransformation;
import org.joml.Vector3f;
import pl.muzyka.mixin.DisplayInvoker;
import pl.muzyka.mixin.TextInvoker;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import java.util.*;

/** Napis w świecie: niewidzialny stojak istniejący tylko po stronie gracza. */
public class Hologram {
    private static ArmorStandEntity stand;

    private static int lineIndex = -1;
    private static List<Slot> slots = List.of();
    private static double blockHeight;
    private static Vec3d anchor = Vec3d.ZERO; // miejsce i kierunek z początku linijki
    private static float anchorYaw;
    private static final Map<Integer, Word> words = new HashMap<>();
    private static final Random random = new Random();
    private static int nextId = -800000;

    private record Word(DisplayEntity.TextDisplayEntity entity, double born, String text, float scale, int color, int k) {}
    private record Slot(String text, float scale, Vec3d at) {}

    static void tick(MinecraftClient client) {
        tickWords(client);
        sparks(client);
        trail(client);
        SkyFx.tick(client);
        String text = Mod.config.words ? null : Mod.line();
        if (!Mod.config.inWorld || text == null || client.world == null || client.player == null) {
            if (stand != null && client.world != null && stand.getEntityWorld() == client.world)
                client.world.removeEntity(stand.getId(), Entity.RemovalReason.DISCARDED);
            stand = null;
            return;
        }
        var player = client.player;
        double distance = 6.0 / Mod.config.size;
        Vec3d forward = Vec3d.fromPolar(0, player.getYaw()).multiply(distance);
        double x = player.getX() + forward.x, z = player.getZ() + forward.z;
        double lift = Mod.config.position == 0 ? -0.22 : Mod.config.position == 2 ? 0.35 : 0;
        double y = player.getEyeY() - 2.475 + distance * (0.12 + lift);

        boolean create = stand == null || stand.isRemoved() || stand.getEntityWorld() != client.world;
        if (create) {
            stand = new ArmorStandEntity((World) client.world, x, y, z) {
                @Override public boolean canHit() { return false; }
                @Override public boolean isPushable() { return false; }
            };
            stand.setId(-774411);
            stand.setInvisible(true);
            stand.setNoGravity(true);
            stand.setCustomNameVisible(true);
        }
        stand.setCustomName(Text.literal(text).setStyle(Mod.style().withColor(Mod.color())));
        stand.setPosition(x, y, z);
        if (create) client.world.addEntity(stand);
    }

    private static void sparks(MinecraftClient client) {
        if (!Mod.config.sparks || Mod.config.sky == 0 || client.isPaused() || client.world == null
                || client.player == null || client.world.getRegistryKey() != World.OVERWORLD
                || random.nextInt(2) != 0) return;
        var p = client.player;
        client.world.addParticleClient(ParticleTypes.END_ROD,
                p.getX() + (random.nextDouble() - 0.5) * 40, p.getY() + 6 + random.nextDouble() * 12,
                p.getZ() + (random.nextDouble() - 0.5) * 40, 0, -0.02, 0);
    }

    private static void trail(MinecraftClient client) {
        if (Mod.config.trail == 0 || client.isPaused() || client.world == null || client.player == null) return;
        var p = client.player;
        double angle = System.currentTimeMillis() / 250.0;
        var type = switch (Mod.config.trail) {
            case 1 -> ParticleTypes.NOTE;
            case 2 -> ParticleTypes.HEART;
            default -> ParticleTypes.END_ROD;
        };
        if (random.nextInt(3) == 0)
            client.world.addParticleClient(type, p.getX() + Math.cos(angle) * 1.2, p.getY() + 0.2,
                    p.getZ() + Math.sin(angle) * 1.2, random.nextDouble(), 0, 0);
    }

    private static void remove(MinecraftClient client, Entity e) {
        if (client.world != null && e.getEntityWorld() == client.world)
            client.world.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);
    }

    private static void tickWords(MinecraftClient client) {
        var c = Mod.config;
        double pos = Player.position();
        boolean on = c.inWorld && c.words && c.lyrics && pos >= 0 && client.world != null && client.player != null;
        double time = pos + c.offset;

        var lines = Lyrics.lines;
        int i = -1;
        while (on && i + 1 < lines.size() && lines.get(i + 1).time() <= time) i++;
        double start = 0, end = 0;
        if (i >= 0) {
            start = lines.get(i).time();
            end = start + c.life;
            if (i + 1 < lines.size()) end = Math.min(end, lines.get(i + 1).time());
        }
        boolean visible = i >= 0 && time < end && !lines.get(i).text().isBlank();

        // stare słowa znikają zanim pojawią się nowe, więc nic na siebie nie nachodzi
        boolean changed = i != lineIndex;
        words.values().removeIf(w -> {
            boolean dead = changed || !visible || time < w.born() || w.entity().getEntityWorld() != client.world;
            if (dead) remove(client, w.entity());
            return dead;
        });
        if (!visible) {
            lineIndex = -1;
            return;
        }
        if (changed) {
            lineIndex = i;
            slots = layout(client, lines.get(i).text().trim().split("\\s+"));
        }

        // słowa rozłożone na większość linijki, żeby nie wyprzedzały śpiewu
        int count = Math.max(1, slots.size());
        double step = Math.max(0.25, Math.min(0.9, (end - start) * 0.75 / count)) * c.gap;
        step = Math.min(step, (end - start) * 0.85 / count);
        for (int k = 0; k < slots.size(); k++) {
            double born = start + k * step;
            if (born <= time && !words.containsKey(k)) spawn(client, k, born);
        }
        for (Word w : words.values()) {
            if (!c.follow) { update(w, time - w.born(), end - time); continue; }
            // słowa płyną za graczem z lekkim opóźnieniem
            var e = w.entity();
            Vec3d now = new Vec3d(e.getX(), e.getY(), e.getZ());
            Vec3d goal = target(client, slots.get(w.k()));
            Vec3d next = now.squaredDistanceTo(goal) > 100 ? goal : now.add(goal.subtract(now).multiply(0.55));
            e.setPosition(next.x, next.y, next.z);
            update(w, time - w.born(), end - time);
        }
    }

    /** Układa słowa linijki w rzędach, każde na własnym miejscu. */
    private static List<Slot> layout(MinecraftClient client, String[] parts) {
        final double maxWidth = 9, gap = 0.35;
        double maxHeight = Mod.config.position == 0 ? 2.2 : Mod.config.position == 2 ? 3 : 4.5;
        int n = parts.length;
        float[] scale = new float[n];
        double[] width = new double[n];
        for (int k = 0; k < n; k++) {
            int px = client.textRenderer.getWidth(Text.literal(parts[k]).setStyle(Mod.style()));
            scale[k] = (float) (Mod.config.size * (1.6 + random.nextDouble() * 1.4));
            width[k] = px * 0.025 * scale[k] * 1.15;
            if (width[k] > maxWidth) {
                scale[k] *= (float) (maxWidth / width[k]);
                width[k] = maxWidth;
            }
        }

        List<int[]> rows = new ArrayList<>(); // {od, do}
        List<Double> heights = new ArrayList<>();
        double total = 0;
        for (int from = 0, to; from < n; from = to) {
            double used = width[from], tallest = scale[from];
            for (to = from + 1; to < n && used + gap + width[to] <= maxWidth; to++) {
                used += gap + width[to];
                tallest = Math.max(tallest, scale[to]);
            }
            rows.add(new int[]{from, to});
            heights.add(tallest * 0.3 + 0.15);
            total += tallest * 0.3 + 0.15;
        }
        double shrink = Math.min(1, maxHeight / total);

        anchor = new Vec3d(client.player.getX(), client.player.getEyeY(), client.player.getZ());
        anchorYaw = client.player.getYaw();
        Slot[] result = new Slot[n];
        blockHeight = total * shrink;
        double top = total * shrink;
        for (int r = 0; r < rows.size(); r++) {
            int from = rows.get(r)[0], to = rows.get(r)[1];
            top -= heights.get(r) * shrink;
            double rowWidth = gap * (to - from - 1);
            for (int k = from; k < to; k++) rowWidth += width[k];
            double x = -rowWidth * shrink / 2 + (random.nextDouble() - 0.5) * 0.8;
            for (int k = from; k < to; k++) {
                double w = width[k] * shrink;
                Vec3d at = new Vec3d(x + w / 2, top, 0); // x = w bok, y = w górę
                result[k] = new Slot(parts[k], (float) (scale[k] * shrink), at);
                x += w + gap * shrink;
            }
        }
        return List.of(result);
    }

    /** Miejsce słowa w świecie przy obecnym położeniu gracza i ustawieniu góra/środek/dół. */
    private static Vec3d target(MinecraftClient client, Slot slot) {
        var p = client.player;
        double base = switch (Mod.config.position) {
            case 0 -> -1.55;
            case 2 -> 1.8;
            default -> -blockHeight / 2;
        };
        boolean follow = Mod.config.follow;
        Vec3d from = follow ? new Vec3d(p.getX(), p.getEyeY(), p.getZ()) : anchor;
        Vec3d forward = Vec3d.fromPolar(0, follow ? p.getYaw() : anchorYaw);
        Vec3d right = new Vec3d(-forward.z, 0, forward.x);
        return from.add(0, base + slot.at().y, 0)
                .add(forward.multiply(7)).add(right.multiply(slot.at().x));
    }

    private static void update(Word w, double age, double left) {
        // wyskoczenie z lekkim przestrzeleniem, na końcu znikanie
        double t = Math.min(age / 0.2, 1) - 1;
        float scale = (float) (w.scale() * Math.max(0.2, 1 + 2.7 * t * t * t + 1.7 * t * t));
        ((DisplayInvoker) (Object) w.entity()).muzyka$transform(
                new AffineTransformation(null, null, new Vector3f(scale, scale, scale), null));
        double fade = 1 - Math.max(0, Math.min(left / 0.35, 1));
        int rgb = w.color();
        if (Mod.COLORS[Mod.config.color] == -1) {
            float hue = (System.currentTimeMillis() % 4000) / 4000f + w.k() * 0.09f;
            rgb = java.awt.Color.HSBtoRGB(hue, 0.75f, 1f) & 0xFFFFFF;
        }
        var text = (TextInvoker) (Object) w.entity();
        text.muzyka$text(Text.literal(w.text()).setStyle(Mod.style().withColor(rgb)));
        text.muzyka$opacity((byte) (int) (255 - 225 * fade));
    }

    private static void spawn(MinecraftClient client, int k, double born) {
        Slot slot = slots.get(k);
        Vec3d at = target(client, slot);
        var e = new DisplayEntity.TextDisplayEntity(EntityType.TEXT_DISPLAY, client.world);
        e.setId(nextId--);
        e.setPosition(at.x, at.y, at.z);
        ((DisplayInvoker) (Object) e).muzyka$billboard(DisplayEntity.BillboardMode.CENTER);
        var text = (TextInvoker) (Object) e;
        text.muzyka$background(0);
        text.muzyka$flags((byte) 1); // cień

        Word w = new Word(e, born, slot.text(), slot.scale(), Mod.color(), k);
        update(w, 0, 1);
        client.world.addEntity(e);
        if (Mod.config.notes)
            client.world.addParticleClient(ParticleTypes.NOTE, at.x, at.y + 1, at.z, random.nextDouble(), 0, 0);
        words.put(k, w);
    }
}
