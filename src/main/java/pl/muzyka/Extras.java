package pl.muzyka;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

public class Extras {
    static Data data;
    private static KeyBinding zoom;
    private static float current = 1f;
    private static long last = System.nanoTime();
    private static int ticks;

    /** Płynne przybliżanie: 1 = normalnie, 0.25 = czterokrotny zoom. */
    private static float level = 0.25f;

    public static boolean scroll(double amount) {
        if (zoom == null || !zoom.isPressed() || MinecraftClient.getInstance().currentScreen != null) return false;
        level = (float) Math.max(0.05, Math.min(0.8, level * Math.pow(0.85, amount)));
        return true;
    }

    public static float zoomFactor() {
        long now = System.nanoTime();
        float dt = Math.min((now - last) / 1e9f, 0.1f);
        last = now;
        float target = zoom != null && zoom.isPressed() ? level : 1f;
        current += (target - current) * Math.min(1f, dt * 14f);
        return current;
    }

    static void init(KeyBinding.Category category) {
        data = Data.load();
        var menu = key("extras", GLFW.GLFW_KEY_B, category);
        zoom = key("zoom", GLFW.GLFW_KEY_C, category);
        KeyBinding[] binds = new KeyBinding[10];
        for (int i = 0; i < 10; i++)
            binds[i] = key("bind" + (i + 1), i < 9 ? GLFW.GLFW_KEY_KP_1 + i : GLFW.GLFW_KEY_KP_0, category);
        Combat.init(category);
        More.init();
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menu.wasPressed()) client.setScreen(new ExtraScreen());
            for (int i = 0; i < 10; i++)
                while (binds[i].wasPressed()) send(client, data.binds[i].trim());
            Player.duck = data.lowMute && client.player != null && client.player.getHealth() <= 6 ? 0.15f : 1f;
            Player.muffled = data.underwater && client.player != null && client.player.isSubmergedInWater();
            if (client.world != null) {
                if (data.noRain) {
                    client.world.setRainGradient(0);
                    client.world.setThunderGradient(0);
                }
                // zamrożona pora dnia, tylko u gracza
                if (data.time > 0) client.world.setTime(client.world.getTime(), new long[]{6000, 12500, 18000}[data.time - 1], false);
                if (data.seen < NewsScreen.VERSION && client.currentScreen == null) {
                    data.seen = NewsScreen.VERSION;
                    data.save();
                    client.setScreen(new NewsScreen());
                }
            }
            if (data.wings && ++ticks % 6 == 0) wings(client);
        });
    }

    private static KeyBinding key(String name, int code, KeyBinding.Category category) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.muzyka." + name, InputUtil.Type.KEYSYM, code, category));
    }

    private static void send(MinecraftClient client, String text) {
        if (client.player == null || text.isEmpty()) return;
        if (text.startsWith("/")) client.player.networkHandler.sendChatCommand(text.substring(1));
        else client.player.networkHandler.sendChatMessage(text);
    }

    static String dimension(MinecraftClient client) {
        return client.world.getRegistryKey().getValue().getPath();
    }

    /** Skrzydła ze światła, widoczne w widoku z trzeciej osoby (F5). */
    private static void wings(MinecraftClient client) {
        var p = client.player;
        if (p == null || client.world == null || client.options.getPerspective().isFirstPerson()) return;
        Vec3d forward = Vec3d.fromPolar(0, p.getYaw());
        Vec3d right = new Vec3d(-forward.z, 0, forward.x);
        for (int i = 1; i <= 6; i++) {
            for (int side : new int[]{-1, 1}) {
                Vec3d at = new Vec3d(p.getX(), p.getY() + 1.1 + Math.sin(i * 0.5) * 0.6, p.getZ())
                        .subtract(forward.multiply(0.4)).add(right.multiply(side * i * 0.22));
                client.world.addParticleClient(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 0, 0, 0);
            }
        }
    }

    static void hud(DrawContext context) {
        var client = MinecraftClient.getInstance();
        var p = client.player;
        if (p == null || client.world == null || client.options.hudHidden) return;
        var font = client.textRenderer;
        Combat.draw(context, client);
        More.draw(context, client);
        int y = 24;
        String dim = dimension(client);
        if (data.coords) {
            String text = "XYZ " + p.getBlockX() + " " + p.getBlockY() + " " + p.getBlockZ();
            if (dim.equals("overworld")) text += "  (Nether: " + Math.floorDiv(p.getBlockX(), 8) + " " + Math.floorDiv(p.getBlockZ(), 8) + ")";
            if (dim.equals("the_nether")) text += "  (Świat: " + p.getBlockX() * 8 + " " + p.getBlockZ() * 8 + ")";
            context.drawText(font, text, 4, y, 0xFFFFFFFF, true);
            y += 11;
        }
        if (data.waypoints) for (Data.Point w : data.points) {
            if (!w.dim.equals(dim)) continue;
            double dx = w.x + 0.5 - p.getX(), dz = w.z + 0.5 - p.getZ();
            double angle = Math.toDegrees(Math.atan2(-dx, dz)) - p.getYaw();
            String arrow = new String[]{"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"}[Math.floorMod((int) Math.round(angle / 45), 8)];
            context.drawText(font, arrow + " " + w.name + "  " + (int) Math.hypot(dx, dz) + " m", 4, y, 0xFF55FFFF, true);
            y += 11;
        }
        if (data.armor) {
            int ay = context.getScaledWindowHeight() - 90;
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                ItemStack stack = p.getEquippedStack(slot);
                if (stack.isEmpty()) continue;
                context.drawItem(stack, 4, ay);
                if (stack.isDamageable()) {
                    int left = stack.getMaxDamage() - stack.getDamage();
                    float part = (float) left / stack.getMaxDamage();
                    int color = part > 0.5f ? 0xFF55FF55 : part > 0.2f ? 0xFFFFFF55 : 0xFFFF5555;
                    context.drawText(font, left + "/" + stack.getMaxDamage(), 24, ay + 4, color, true);
                }
                ay += 18;
            }
        }
    }
}
