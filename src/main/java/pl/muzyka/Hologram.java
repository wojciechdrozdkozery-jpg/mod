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

    private static final double LIFE = 3.0;
    private static final Map<String, Word> words = new HashMap<>();
    private static final Random random = new Random();
    private static int nextId = -800000;

    private record Word(DisplayEntity.TextDisplayEntity entity, double born, String text, float scale, int color) {}

    static void tick(MinecraftClient client) {
        tickWords(client);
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
        double y = player.getEyeY() - 2.475 + distance * 0.12;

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

    private static void remove(MinecraftClient client, Entity e) {
        if (client.world != null && e.getEntityWorld() == client.world)
            client.world.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);
    }

    private static void tickWords(MinecraftClient client) {
        var c = Mod.config;
        double pos = Player.position();
        boolean on = c.inWorld && c.words && c.lyrics && pos >= 0 && client.world != null && client.player != null;
        double time = pos + c.offset;

        words.values().removeIf(w -> {
            double age = time - w.born();
            boolean dead = !on || age < 0 || age > LIFE || w.entity().getEntityWorld() != client.world;
            if (dead) remove(client, w.entity());
            return dead;
        });
        if (!on) return;

        var lines = Lyrics.lines;
        int i = -1;
        while (i + 1 < lines.size() && lines.get(i + 1).time() <= time) i++;
        if (i >= 0 && !lines.get(i).text().isBlank()) {
            var line = lines.get(i);
            String[] parts = line.text().trim().split("\\s+");
            double length = i + 1 < lines.size() ? lines.get(i + 1).time() - line.time() : 4;
            double step = Math.min(0.45, length / (parts.length + 0.5));
            for (int k = 0; k < parts.length; k++) {
                double born = line.time() + k * step;
                String key = i + ":" + k;
                if (born <= time && time - born < 0.3 && !words.containsKey(key)) spawn(client, key, parts[k], k, born);
            }
        }

        for (Word w : words.values()) update(w, time - w.born());
    }

    private static void update(Word w, double age) {
        // wyskoczenie z lekkim przestrzeleniem
        double t = Math.min(age / 0.2, 1) - 1;
        float scale = (float) (w.scale() * Math.max(0.2, 1 + 2.7 * t * t * t + 1.7 * t * t));
        ((DisplayInvoker) (Object) w.entity()).muzyka$transform(
                new AffineTransformation(null, null, new Vector3f(scale, scale, scale), null));
        // pod koniec przechodzi w fiolet i znika
        double fade = Math.max(0, Math.min((age - (LIFE - 1.2)) / 1.2, 1));
        int rgb = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int from = (w.color() >> shift) & 255, to = (0x9A30D0 >> shift) & 255;
            rgb |= (int) (from + (to - from) * fade) << shift;
        }
        var text = (TextInvoker) (Object) w.entity();
        text.muzyka$text(Text.literal(w.text()).setStyle(Mod.style().withColor(rgb)));
        text.muzyka$opacity((byte) (int) (255 - 225 * fade));
    }

    private static void spawn(MinecraftClient client, String key, String word, int k, double born) {
        var player = client.player;
        Vec3d forward = Vec3d.fromPolar(0, player.getYaw());
        Vec3d right = new Vec3d(-forward.z, 0, forward.x);
        double side = ((k % 3) - 1) * 2.2 + (random.nextDouble() - 0.5) * 1.2;
        double up = random.nextDouble() * 2.0 - 0.7;
        Vec3d at = new Vec3d(player.getX(), player.getEyeY() + up, player.getZ())
                .add(forward.multiply(5.5 + random.nextDouble() * 1.5)).add(right.multiply(side));

        var e = new DisplayEntity.TextDisplayEntity(EntityType.TEXT_DISPLAY, client.world);
        e.setId(nextId--);
        e.setPosition(at.x, at.y, at.z);
        ((DisplayInvoker) (Object) e).muzyka$billboard(DisplayEntity.BillboardMode.CENTER);
        var text = (TextInvoker) (Object) e;
        text.muzyka$background(0);
        text.muzyka$flags((byte) 1); // cień

        int base = Mod.color();
        float[] hsb = java.awt.Color.RGBtoHSB((base >> 16) & 255, (base >> 8) & 255, base & 255, null);
        int color = java.awt.Color.HSBtoRGB(hsb[0] + (random.nextFloat() - 0.6f) * 0.2f, hsb[1], hsb[2]) & 0xFFFFFF;
        float scale = (float) (Mod.config.size * (1.6 + random.nextDouble() * 2.2));

        Word w = new Word(e, born, word, scale, color);
        update(w, 0);
        client.world.addEntity(e);
        client.world.addParticleClient(ParticleTypes.NOTE, at.x, at.y + 1, at.z, random.nextDouble(), 0, 0);
        words.put(key, w);
    }
}
