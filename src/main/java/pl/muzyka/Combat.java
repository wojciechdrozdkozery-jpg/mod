package pl.muzyka;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;
import java.util.Locale;

/** Combo, zasięg ciosu, życie celu, efekty mikstur, pomiar i celownik. */
public class Combat {
    private static int combo;
    private static double reach;
    private static long lastHit;
    private static BlockPos first, second;

    static void init(KeyBinding.Category category) {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient() && entity instanceof LivingEntity) {
                long now = System.currentTimeMillis();
                combo = now - lastHit < 3000 ? combo + 1 : 1;
                lastHit = now;
                reach = Math.sqrt(entity.getBoundingBox().squaredMagnitude(player.getEyePos()));
            }
            return ActionResult.PASS;
        });
        var measure = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.muzyka.measure", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_J, category));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player != null && client.player.hurtTime > 0) combo = 0;
            while (measure.wasPressed()) {
                if (second != null) first = second = null; // trzecie naciśnięcie czyści
                else if (client.crosshairTarget instanceof BlockHitResult block && block.getType() == HitResult.Type.BLOCK) {
                    if (first == null) first = block.getBlockPos();
                    else second = block.getBlockPos();
                }
            }
        });
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, vanilla -> (context, counter) -> {
            int style = Extras.data.crosshair;
            if (style == 0) {
                vanilla.render(context, counter);
                return;
            }
            if (!MinecraftClient.getInstance().options.getPerspective().isFirstPerson()) return;
            int x = context.getScaledWindowWidth() / 2, y = context.getScaledWindowHeight() / 2;
            int color = More.CROSS_COLORS[Extras.data.crossColor];
            if (Extras.data.targetColor && MinecraftClient.getInstance().targetedEntity instanceof LivingEntity)
                color = 0xFFFF3030;
            for (int dx = -6; dx <= 6; dx++)
                for (int dy = -6; dy <= 6; dy++)
                    if (pixel(style, dx, dy)) context.fill(x + dx, y + dy, x + dx + 1, y + dy + 1, color);
        });
    }

    /** Kształt celownika: czy zapalić piksel o danym przesunięciu od środka. */
    private static boolean pixel(int style, int x, int y) {
        int ax = Math.abs(x), ay = Math.abs(y), far = Math.max(ax, ay);
        return switch (style) {
            case 1 -> (x == 0 || y == 0) && far <= 5; // krzyżyk
            case 2 -> far <= 1; // kropka
            case 3 -> Math.round(Math.hypot(x, y)) == 5; // kółko
            case 4 -> ax == ay && ax <= 4; // X
            case 5 -> far == 4; // kwadrat
            case 6 -> (y == 0 && ax <= 5) || (x == 0 && y >= 0 && y <= 5); // T
            case 7 -> (x == 0 || y == 0) && far >= 3 && far <= 6; // z przerwą
            default -> ax + ay == 5; // romb
        };
    }

    static void draw(DrawContext context, MinecraftClient client) {
        var data = Extras.data;
        var font = client.textRenderer;
        int width = context.getScaledWindowWidth(), right = width - 4, y = 60;
        if (data.potions) for (StatusEffectInstance effect : client.player.getStatusEffects()) {
            int seconds = effect.getDuration() / 20;
            String text = effect.getEffectType().value().getName().getString() + " " + (effect.getAmplifier() + 1) + "  "
                    + (effect.isInfinite() ? "∞" : String.format("%d:%02d", seconds / 60, seconds % 60));
            context.drawText(font, text, right - font.getWidth(text), y, 0xFFFFAAFF, true);
            y += 11;
        }
        if (System.currentTimeMillis() - lastHit < 3000) {
            if (data.combo && combo > 0)
                context.drawText(font, "Combo x" + combo, width / 2 + 12, context.getScaledWindowHeight() / 2 - 12, 0xFFFFAA00, true);
            if (data.reach)
                context.drawText(font, String.format(Locale.ROOT, "%.2f m", reach), width / 2 + 12,
                        context.getScaledWindowHeight() / 2 + 4, 0xFFFFFFFF, true);
        }
        if (data.mobHealth && client.targetedEntity instanceof LivingEntity target) {
            String text = target.getName().getString() + "  " + (int) Math.ceil(target.getHealth()) + "/" + (int) target.getMaxHealth() + " ♥";
            context.drawCenteredTextWithShadow(font, text, width / 2, 46, 0xFFFFFFFF);
            float part = Math.max(0, Math.min(1, target.getHealth() / target.getMaxHealth()));
            context.fill(width / 2 - 50, 57, width / 2 + 50, 61, 0xA0000000);
            context.fill(width / 2 - 50, 57, width / 2 - 50 + (int) (100 * part), 61, 0xFFFF4040);
        }
        if (first != null) {
            String text = second == null ? "Punkt A ustawiony, wciśnij J na drugim bloku"
                    : String.format(Locale.ROOT, "Odległość: %.1f bloków (X %d, Y %d, Z %d)",
                    Math.sqrt(first.getSquaredDistance(second)), Math.abs(second.getX() - first.getX()),
                    Math.abs(second.getY() - first.getY()), Math.abs(second.getZ() - first.getZ()));
            context.drawCenteredTextWithShadow(font, text, width / 2, context.getScaledWindowHeight() / 2 + 20, 0xFF80FFFF);
        }
    }
}
