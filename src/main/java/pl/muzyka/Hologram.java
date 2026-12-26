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

    private static final Random random = new Random();


    static void tick(MinecraftClient client) {
        Words.tick(client);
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
}
