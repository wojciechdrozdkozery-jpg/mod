package pl.muzyka;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Napis w świecie: niewidzialny stojak istniejący tylko po stronie gracza. */
public class Hologram {
    private static ArmorStandEntity stand;

    static void tick(MinecraftClient client) {
        String text = Mod.line();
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
}
