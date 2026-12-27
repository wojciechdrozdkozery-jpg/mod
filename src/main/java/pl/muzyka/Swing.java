package pl.muzyka;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;

/** Własne animacje machania ręką (tylko widok z pierwszej osoby). */
public class Swing {
    public static void apply(MatrixStack matrices, float side, float progress) {
        if (progress <= 0) return;
        float wave = (float) Math.sin(progress * Math.PI);
        switch (Mod.config.swing) {
            case 1 -> { // obrót przedmiotu
                matrices.translate(side * 0.56f, -0.52f, -0.72f);
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * progress * 360));
                matrices.translate(-side * 0.56f, 0.52f, 0.72f);
            }
            case 2 -> matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-wave * 25)); // mocny zamach
            case 3 -> matrices.translate(0, 0, -wave * 0.6f); // pchnięcie
            case 4 -> matrices.translate(0, wave * 0.35f, 0); // podskok
            default -> {}
        }
    }
}
