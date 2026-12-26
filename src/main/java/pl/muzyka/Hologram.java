package pl.muzyka;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import java.util.*;

/** Napis w świecie: niewidzialny stojak istniejący tylko po stronie gracza. */
public class Hologram {
    private static ArmorStandEntity stand;

    private static final double LIFE = 2.5;
    private static final Map<String, Word> words = new HashMap<>();
    private static final Random random = new Random();
    private static int nextId = -800000;

    private record Word(ArmorStandEntity entity, Vec3d base, double born, String text) {}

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

    private static void remove(MinecraftClient client, ArmorStandEntity e) {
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

        for (Word w : words.values()) {
            double age = time - w.born();
            double pop = 1 - Math.pow(1 - Math.min(age / 0.25, 1), 3);
            w.entity().setPosition(w.base().x, w.base().y - 0.35 * (1 - pop) + age * 0.12, w.base().z);
            // biały -> wybrany kolor, na końcu przygasa
            double mix = Math.min(age / 0.5, 1), light = Math.min((LIFE - age) / 0.6, 1);
            int target = Mod.color(), rgb = 0;
            for (int shift = 0; shift <= 16; shift += 8) {
                double channel = 255 + (((target >> shift) & 255) - 255) * mix;
                rgb |= (int) (channel * Math.max(0.25, light)) << shift;
            }
            w.entity().setCustomName(Text.literal(w.text()).setStyle(Mod.style().withColor(rgb)));
        }
    }

    private static void spawn(MinecraftClient client, String key, String text, int k, double born) {
        var player = client.player;
        double distance = 6.0 / Mod.config.size;
        Vec3d forward = Vec3d.fromPolar(0, player.getYaw());
        Vec3d right = new Vec3d(-forward.z, 0, forward.x);
        double side = ((k % 3) - 1 + (random.nextDouble() - 0.5) * 0.5) * distance * 0.28;
        double up = (random.nextDouble() - 0.3) * distance * 0.22;
        Vec3d at = new Vec3d(player.getX(), player.getEyeY() - 2.475 + up, player.getZ())
                .add(forward.multiply(distance)).add(right.multiply(side));
        var e = new ArmorStandEntity((World) client.world, at.x, at.y, at.z) {
            @Override public boolean canHit() { return false; }
            @Override public boolean isPushable() { return false; }
        };
        e.setId(nextId--);
        e.setInvisible(true);
        e.setNoGravity(true);
        e.setCustomNameVisible(true);
        e.setCustomName(Text.literal(text).setStyle(Mod.style()));
        client.world.addEntity(e);
        client.world.addParticleClient(ParticleTypes.NOTE, at.x, at.y + 2.8, at.z, random.nextDouble(), 0, 0);
        words.put(key, new Word(e, at, born, text));
    }
}
