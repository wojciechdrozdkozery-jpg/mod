package pl.muzyka;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.io.File;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

/** Nagrywa obraz prosto z gry, więc działa też na Waylandzie i bez OBS. Koduje ffmpeg. */
public class Recorder {
    private static volatile boolean recording;
    private static boolean keyDown;
    private static final BlockingQueue<NativeImage> frames = new ArrayBlockingQueue<>(3);

    static boolean active() { return recording; }

    static void tick(MinecraftClient client) {
        boolean down = GLFW.glfwGetKey(client.getWindow().getHandle(), GLFW.GLFW_KEY_F8) == GLFW.GLFW_PRESS;
        if (down && !keyDown && client.currentScreen == null) toggle();
        keyDown = down;
        if (recording)
            ScreenshotRecorder.takeScreenshot(client.getFramebuffer(), image -> {
                if (!recording || !frames.offer(image)) image.close();
            });
    }

    static void toggle() {
        if (recording) {
            recording = false;
            say("Zapisuję nagranie...");
            return;
        }
        recording = true;
        Thread t = new Thread(Recorder::write, "muzyka-nagrywanie");
        t.start();
        say("Nagrywam. F8 kończy");
    }

    static void stop() { recording = false; }

    private static Process ffmpeg(Path output, int width, int height, boolean sound) throws Exception {
        List<String> command = new ArrayList<>(List.of(Player.tool("ffmpeg"), "-y",
                "-thread_queue_size", "64", "-use_wallclock_as_timestamps", "1", "-f", "rawvideo",
                "-pix_fmt", "bgra", "-video_size", width + "x" + height, "-i", "pipe:0"));
        if (sound)
            command.addAll(List.of("-thread_queue_size", "512", "-f", "pulse", "-i", "@DEFAULT_MONITOR@",
                    "-c:a", "aac", "-b:a", "192k", "-shortest"));
        command.addAll(List.of("-c:v", "libx264", "-preset", "veryfast", "-crf", "18", "-pix_fmt", "yuv420p",
                "-r", "20", output.toString()));
        return new ProcessBuilder(command)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(new File(output.getParent().toFile(), "ffmpeg.log")).start();
    }

    /** Folder "nagrania" w folderze gry (obok mods i config). */
    private static Path folder() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("nagrania").toAbsolutePath();
    }

    private static void write() {
        Process process = null;
        try {
            Path dir = folder();
            Files.createDirectories(dir);
            Path output = dir.resolve("nagranie-" + System.currentTimeMillis() / 1000 + ".mp4");
            OutputStream out = null;
            int width = 0, height = 0, step = 1;
            boolean sound = true;
            long started = 0;
            ByteBuffer buffer = null;
            while (recording) {
                NativeImage image = frames.poll(100, TimeUnit.MILLISECONDS);
                if (image == null) continue;
                try {
                    if (process == null) {
                        step = Math.max(1, (image.getWidth() + 1919) / 1920);
                        width = image.getWidth() / step & ~1;
                        height = image.getHeight() / step & ~1;
                        buffer = ByteBuffer.allocate(width * height * 4).order(ByteOrder.LITTLE_ENDIAN);
                        process = ffmpeg(output, width, height, sound);
                        out = process.getOutputStream();
                        started = System.currentTimeMillis();
                    }
                    // bez nagrywania dźwięku w systemie: próbujemy jeszcze raz sam obraz
                    if (!process.isAlive()) {
                        if (!sound || System.currentTimeMillis() - started > 4000) throw new Exception("ffmpeg");
                        sound = false;
                        process = null;
                        say("Nagrywam bez dźwięku. F8 kończy");
                        continue;
                    }
                    buffer.clear();
                    for (int y = 0; y < height; y++)
                        for (int x = 0; x < width; x++)
                            buffer.putInt(image.getColorArgb(Math.min(x * step, image.getWidth() - 1),
                                    Math.min(y * step, image.getHeight() - 1)));
                    try {
                        out.write(buffer.array());
                    } catch (java.io.IOException e) {
                        process.waitFor(1, TimeUnit.SECONDS);
                    }
                } finally {
                    image.close();
                }
            }
            if (process != null) {
                try { out.close(); } catch (java.io.IOException ignored) {}
                if (!process.waitFor(8, TimeUnit.SECONDS)) {
                    process.destroy();
                    process.waitFor(5, TimeUnit.SECONDS);
                }
                // sprawdzamy, czy film naprawdę powstał
                if (!Files.isRegularFile(output) || Files.size(output) == 0) throw new Exception("brak pliku");
                say("Zapisano: " + output);
                net.minecraft.util.Util.getOperatingSystem().open(dir.toUri());
            }
        } catch (Exception e) {
            if (process != null) process.destroy();
            say("Nagrywanie się nie udało. Zajrzyj do nagrania/ffmpeg.log");
        }
        recording = false;
        NativeImage left;
        while ((left = frames.poll()) != null) left.close();
    }

    private static void say(String text) {
        var client = MinecraftClient.getInstance();
        client.execute(() -> {
            if (client.player != null) client.player.sendMessage(Text.literal(L.tr(text)), false);
        });
    }
}
