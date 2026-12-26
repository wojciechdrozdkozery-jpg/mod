package pl.muzyka;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.world.World;
import org.joml.Vector3f;
import pl.muzyka.mixin.DisplayInvoker;
import pl.muzyka.mixin.TextInvoker;
import java.util.*;

/** Zorza polarna i spadające gwiazdy, widoczne tylko u gracza. */
public class SkyFx {
    private static final int STRIPS = 28, TAIL = 7;
    private static final List<DisplayEntity.TextDisplayEntity> aurora = new ArrayList<>();
    private static final List<DisplayEntity.TextDisplayEntity> star = new ArrayList<>();
    private static final Random random = new Random();
    private static int nextId = -900000;
    private static int starAge = -1;
    private static double sx, sy, sz, dx, dz;

    static void tick(MinecraftClient client) {
        boolean world = client.world != null && client.player != null
                && client.world.getRegistryKey() == World.OVERWORLD;
        if (client.isPaused()) return;
        if (world && Mod.config.aurora) aurora(client);
        else clear(client, aurora);
        if (world && Mod.config.shooting) shooting(client);
        else {
            clear(client, star);
            starAge = -1;
        }
    }

    private static void clear(MinecraftClient client, List<DisplayEntity.TextDisplayEntity> list) {
        for (var e : list)
            if (client.world != null && e.getEntityWorld() == client.world)
                client.world.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);
        list.clear();
    }

    private static DisplayEntity.TextDisplayEntity create(MinecraftClient client, double x, double y, double z) {
        var e = new DisplayEntity.TextDisplayEntity(EntityType.TEXT_DISPLAY, client.world);
        e.setId(nextId--);
        e.setPosition(x, y, z);
        var display = (DisplayInvoker) (Object) e;
        display.muzyka$billboard(DisplayEntity.BillboardMode.VERTICAL);
        display.muzyka$brightness(Brightness.FULL);
        display.muzyka$range(4f);
        client.world.addEntity(e);
        return e;
    }

    private static void scale(DisplayEntity.TextDisplayEntity e, float x, float y) {
        ((DisplayInvoker) (Object) e).muzyka$transform(
                new AffineTransformation(null, null, new Vector3f(x, y, 1), null));
    }

    private static void aurora(MinecraftClient client) {
        if (!aurora.isEmpty() && aurora.get(0).getEntityWorld() != client.world) aurora.clear();
        var p = client.player;
        while (aurora.size() < STRIPS * 2) aurora.add(create(client, p.getX(), p.getY() + 30, p.getZ() - 45));
        double time = System.currentTimeMillis() / 1000.0;
        for (int n = 0; n < aurora.size(); n++) {
            int i = n / 2;
            boolean upper = n % 2 == 1;
            var e = aurora.get(n);
            // łuk na północnym niebie, który faluje
            double angle = -Math.PI / 2 + (i - STRIPS / 2.0) * 0.075;
            double radius = 46 + Math.sin(time * 0.5 + i * 0.4) * 4;
            double height = 22 + Math.sin(time * 0.8 + i * 0.55) * 3 + (upper ? 7 : 0);
            e.setPosition(p.getX() + Math.cos(angle) * radius, p.getY() + height, p.getZ() + Math.sin(angle) * radius);
            double wave = (Math.sin(time * 1.3 + i * 0.7) + 1) / 2;
            float hue = (float) ((upper ? 0.74 : 0.40) + Math.sin(time * 0.2 + i * 0.15) * 0.08);
            int alpha = (int) ((upper ? 18 : 40) + wave * (upper ? 30 : 55));
            var text = (TextInvoker) (Object) e;
            text.muzyka$text(Text.literal(" "));
            text.muzyka$background(alpha << 24 | (java.awt.Color.HSBtoRGB(hue, 0.75f, 1f) & 0xFFFFFF));
            scale(e, 26, upper ? 40 : 28);
        }
    }

    private static void shooting(MinecraftClient client) {
        var p = client.player;
        if (!star.isEmpty() && star.get(0).getEntityWorld() != client.world) {
            star.clear();
            starAge = -1;
        }
        if (starAge < 0) {
            if (random.nextInt(60) != 0) return;
            starAge = 0;
            double angle = random.nextDouble() * Math.PI * 2;
            sx = Math.cos(angle) * 35;
            sz = Math.sin(angle) * 35;
            sy = 28 + random.nextDouble() * 10;
            dx = -Math.sin(angle) * 1.8;
            dz = Math.cos(angle) * 1.8;
            for (int i = 0; i < TAIL; i++) {
                var e = create(client, p.getX() + sx, p.getY() + sy, p.getZ() + sz);
                var text = (TextInvoker) (Object) e;
                text.muzyka$background(0);
                text.muzyka$text(Text.literal("✦").withColor(i == 0 ? 0xFFFFFF : 0x9FD8FF));
                text.muzyka$opacity((byte) (255 - i * 30));
                scale(e, 9 - i, 9 - i);
                star.add(e);
            }
        }
        starAge++;
        for (int i = 0; i < star.size(); i++) {
            double t = Math.max(0, starAge - i * 0.8);
            star.get(i).setPosition(p.getX() + sx + dx * t, p.getY() + sy - 0.45 * t, p.getZ() + sz + dz * t);
        }
        if (starAge > 35) {
            clear(client, star);
            starAge = -1;
        }
    }
}
