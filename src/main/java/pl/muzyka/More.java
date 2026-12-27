package pl.muzyka;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import pl.muzyka.mixin.DisplayInvoker;
import pl.muzyka.mixin.TextInvoker;
import java.util.*;

/** Waypointy w świecie, zasięg bicia, zbroja przeciwnika, historia czatu i dynia. */
public class More {
    static final int[] CROSS_COLORS = {0xFF00FFAA, 0xFFFFFFFF, 0xFFFFFF40, 0xFF40C0FF, 0xFFFF60FF};
    static final String[] CROSS_NAMES = {"zielony", "biały", "żółty", "niebieski", "różowy"};
    static final LinkedList<String> chat = new LinkedList<>();
    private static final Map<Data.Point, DisplayEntity.TextDisplayEntity> marks = new HashMap<>();
    private static int nextId = -900000, ticks;

    private static void remember(Text message) {
        chat.addFirst(message.getString());
        if (chat.size() > 7) chat.removeLast();
    }

    static void init() {
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, time) -> remember(message));
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> { if (!overlay) remember(message); });
        ClientTickEvents.END_CLIENT_TICK.register(More::beacons);
        HudElementRegistry.replaceElement(VanillaHudElements.MISC_OVERLAYS, vanilla -> (context, counter) -> {
            var player = MinecraftClient.getInstance().player;
            if (Extras.data.noPumpkin && player != null
                    && player.getEquippedStack(EquipmentSlot.HEAD).isOf(Items.CARVED_PUMPKIN)) return;
            vanilla.render(context, counter);
        });
    }

    /** Znacznik z nazwą, widoczny przez ściany, w kierunku waypointa. */
    private static void beacons(MinecraftClient client) {
        var data = Extras.data;
        var player = client.player;
        ticks++;
        marks.entrySet().removeIf(mark -> {
            boolean dead = client.world == null || mark.getValue().getEntityWorld() != client.world
                    || !data.beacons || !data.points.contains(mark.getKey());
            if (dead && client.world != null && mark.getValue().getEntityWorld() == client.world)
                client.world.removeEntity(mark.getValue().getId(), Entity.RemovalReason.DISCARDED);
            return dead;
        });
        if (!data.beacons || player == null || client.world == null) return;
        String dimension = Extras.dimension(client);
        for (Data.Point point : data.points) {
            if (!point.dim.equals(dimension)) continue;
            Vec3d target = new Vec3d(point.x + 0.5, point.y + 2, point.z + 0.5);
            Vec3d eye = player.getEyePos(), way = target.subtract(eye);
            double distance = way.length();
            // dalekie punkty pokazujemy bliżej, w tym samym kierunku
            double shown = Math.min(distance, 30);
            Vec3d at = distance < 0.1 ? target : eye.add(way.multiply(shown / distance));
            var mark = marks.get(point);
            boolean create = mark == null;
            if (create) {
                mark = new DisplayEntity.TextDisplayEntity(EntityType.TEXT_DISPLAY, client.world);
                mark.setId(nextId--);
                var display = (DisplayInvoker) (Object) mark;
                display.muzyka$billboard(DisplayEntity.BillboardMode.CENTER);
                display.muzyka$brightness(Brightness.FULL);
                ((TextInvoker) (Object) mark).muzyka$flags((byte) 2); // widoczne przez bloki
                marks.put(point, mark);
            }
            mark.setPosition(at.x, at.y, at.z);
            float scale = (float) Math.max(0.6, shown * 0.12);
            ((DisplayInvoker) (Object) mark).muzyka$transform(new net.minecraft.util.math.AffineTransformation(
                    null, null, new org.joml.Vector3f(scale, scale, scale), null));
            ((TextInvoker) (Object) mark).muzyka$text(Text.literal("◆ " + point.name + " " + (int) distance + " m")
                    .withColor(0x55FFFF));
            if (create) client.world.addEntity(mark);
            // słup światła, gdy punkt jest blisko
            if (distance < 60 && ticks % 10 == 0)
                for (int i = 0; i < 8; i++)
                    client.world.addParticleClient(ParticleTypes.END_ROD, target.x, point.y + i, target.z, 0, 0.02, 0);
        }
    }

    static void draw(DrawContext context, MinecraftClient client) {
        var data = Extras.data;
        var player = client.player;
        int middle = context.getScaledWindowWidth() / 2;
        if (data.range) {
            Vec3d eye = player.getEyePos(), end = eye.add(player.getRotationVec(1).multiply(8));
            double best = Double.MAX_VALUE;
            for (Entity entity : client.world.getEntities()) {
                if (entity == player || !(entity instanceof LivingEntity) || entity.isInvisible()) continue;
                var hit = entity.getBoundingBox().raycast(eye, end);
                if (hit.isPresent() && player.canSee(entity)) best = Math.min(best, eye.distanceTo(hit.get()));
            }
            if (best <= 8) {
                double reach = player.getEntityInteractionRange();
                boolean ok = best <= reach;
                String text = String.format(Locale.ROOT, "%.1f / %.1f m %s", best, reach, ok ? "✔ BIJ" : "✘ za daleko");
                context.drawCenteredTextWithShadow(client.textRenderer, text, middle,
                        context.getScaledWindowHeight() / 2 + 32, ok ? 0xFF55FF55 : 0xFFFF5555);
            }
        }
        if (data.enemyArmor && client.targetedEntity instanceof LivingEntity target) {
            int x = middle - 45;
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.HEAD,
                    EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                ItemStack stack = target.getEquippedStack(slot);
                if (!stack.isEmpty()) context.drawItem(stack, x, 64);
                x += 18;
            }
        }
    }
}
