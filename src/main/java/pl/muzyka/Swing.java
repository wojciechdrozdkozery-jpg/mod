package pl.muzyka;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;

/** Własne animacje machania ręką (tylko widok z pierwszej osoby). */
public class Swing {
    public static void apply(MatrixStack matrices, float side, float progress) {
        if (progress <= 0) return;
        float wave = (float) Math.sin(progress * Math.PI);
        float smooth = (float) Math.sin(Math.sqrt(progress) * Math.PI); // szybki start, miękki powrót
        switch (Mod.config.swing) {
            case 1 -> { // obrót przedmiotu
                matrices.translate(side * 0.56f, -0.52f, -0.72f);
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * progress * 360));
                matrices.translate(-side * 0.56f, 0.52f, 0.72f);
            }
            case 2 -> matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-wave * 25)); // mocny zamach
            case 3 -> matrices.translate(0, 0, -wave * 0.6f); // pchnięcie
            case 4 -> matrices.translate(0, wave * 0.35f, 0); // podskok
            case 5 -> { // młynek wokół pionowej osi
                matrices.translate(side * 0.56f, -0.52f, -0.72f);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * progress * 360));
                matrices.translate(-side * 0.56f, 0.52f, 0.72f);
            }
            case 6 -> { // cięcie po skosie
                matrices.translate(-side * smooth * 0.35f, smooth * 0.12f, -smooth * 0.2f);
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * smooth * 35));
            }
            case 7 -> { // uderzenie z góry
                matrices.translate(0, smooth * 0.3f, -smooth * 0.25f);
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-smooth * 30));
            }
            case 8 -> matrices.translate(side * (float) Math.sin(progress * Math.PI * 2) * 0.25f, wave * 0.15f, 0); // fala
            default -> {}
        }
    }
}
