package pl.muzyka;

import net.minecraft.client.MinecraftClient;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.util.math.Vec3d;

/** Skrzydła z cząsteczek, widoczne w widoku z trzeciej osoby (F5). */
public class Wings {
    static final String[] NAMES = {"brak", "anioł", "demon", "motyl", "smok"};
    static final String[] COLOR_NAMES = {"białe", "czerwone", "fioletowe", "niebieskie", "złote", "czarne", "tęcza"};
    private static final int[] COLORS = {0xFFFFFF, 0xFF2020, 0xA030FF, 0x30A0FF, 0xFFC020, 0x101010, -1};
    // kontury prawego skrzydła: {w bok, w górę}
    private static final double[][][] SHAPES = {
            {{0.1, 0}, {0.6, 0.7}, {1.3, 0.8}, {1.1, 0.3}, {0.9, -0.1}, {0.6, -0.4}, {0.1, -0.2}},
            {{0.1, 0}, {0.5, 0.8}, {1.4, 0.9}, {1.0, 0.2}, {0.9, 0.5}, {0.6, 0}, {0.45, 0.3}, {0.1, -0.2}},
            {{0.1, 0}, {0.7, 0.8}, {1.1, 0.6}, {0.8, 0.1}, {0.2, -0.05}, {0.7, -0.3}, {0.5, -0.7}, {0.1, -0.2}},
            {{0.1, 0}, {0.8, 0.9}, {1.8, 1.0}, {1.4, 0.4}, {1.5, -0.2}, {0.9, 0.1}, {0.8, -0.5}, {0.1, -0.2}}};

    static void spawn(MinecraftClient client, int style, int color) {
        var player = client.player;
        if (player == null || client.world == null || client.options.getPerspective().isFirstPerson()) return;
        Vec3d forward = Vec3d.fromPolar(0, player.bodyYaw);
        Vec3d right = new Vec3d(-forward.z, 0, forward.x);
        Vec3d back = new Vec3d(player.getX(), player.getY() + 1.15, player.getZ()).subtract(forward.multiply(0.35));
        long now = System.currentTimeMillis();
        double flap = Math.sin(now / 250.0) * 0.35;
        double[][] shape = SHAPES[style - 1];
        for (int i = 0; i + 1 < shape.length; i++) {
            for (int step = 0; step < 4; step++) {
                double t = step / 4.0;
                double out = shape[i][0] + (shape[i + 1][0] - shape[i][0]) * t;
                double up = shape[i][1] + (shape[i + 1][1] - shape[i][1]) * t;
                int rgb = COLORS[color] != -1 ? COLORS[color]
                        : java.awt.Color.HSBtoRGB((float) (out * 0.5 + (now % 3000) / 3000.0), 0.8f, 1f) & 0xFFFFFF;
                var dust = new DustParticleEffect(rgb, 0.6f);
                for (int side : new int[]{-1, 1}) {
                    Vec3d at = back.add(right.multiply(side * out * Math.cos(flap)))
                            .subtract(forward.multiply(out * Math.sin(flap) + 0.05)).add(0, up, 0);
                    client.world.addParticleClient(dust, at.x, at.y, at.z, 0, 0, 0);
                }
            }
        }
    }
}
