package pl.muzyka;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/** Nagrywanie ekranu z dźwiękiem przez ffmpeg (Linux, sesja X11). */
public class Recorder {
    private static Process process;
    private static Path output;
    private static boolean keyDown;

    static boolean active() { return process != null; }

    static void tick(MinecraftClient client) {
        boolean down = GLFW.glfwGetKey(client.getWindow().getHandle(), GLFW.GLFW_KEY_F8) == GLFW.GLFW_PRESS;
        if (down && !keyDown && client.currentScreen == null) toggle();
        keyDown = down;
        if (process != null && !process.isAlive()) {
            process = null;
            say("Nagrywanie się nie udało. Zajrzyj do muzyka-nagrania/ffmpeg.log");
        }
    }

    static void toggle() {
        if (process != null) {
            stop();
            return;
        }
        String display = System.getenv("DISPLAY");
        if (display == null || "wayland".equals(System.getenv("XDG_SESSION_TYPE"))) {
            say("Tu nagrywanie z moda nie działa. Użyj programu OBS Studio");
            return;
        }
        try {
            Path dir = Path.of(System.getProperty("user.home"), "muzyka-nagrania");
            Files.createDirectories(dir);
            output = dir.resolve("nagranie-" + System.currentTimeMillis() / 1000 + ".mp4");
            var window = MinecraftClient.getInstance().getWindow();
            int[] x = new int[1], y = new int[1], width = new int[1], height = new int[1];
            GLFW.glfwGetWindowPos(window.getHandle(), x, y);
            GLFW.glfwGetWindowSize(window.getHandle(), width, height);
            process = new ProcessBuilder(Player.tool("ffmpeg"), "-y",
                    "-thread_queue_size", "512", "-f", "x11grab", "-framerate", "30",
                    "-video_size", (width[0] & ~1) + "x" + (height[0] & ~1),
                    "-i", display + "+" + Math.max(0, x[0]) + "," + Math.max(0, y[0]),
                    "-thread_queue_size", "512", "-f", "pulse", "-i", "@DEFAULT_MONITOR@",
                    "-c:v", "libx264", "-preset", "ultrafast", "-pix_fmt", "yuv420p", "-c:a", "aac", output.toString())
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(new File(dir.toFile(), "ffmpeg.log")).start();
            say("Nagrywam. F8 kończy");
        } catch (Exception e) {
            say("Błąd nagrywania: " + e.getMessage());
        }
    }

    static void stop() {
        Process p = process;
        if (p == null) return;
        process = null;
        try {
            p.getOutputStream().write('q'); // ffmpeg kończy i poprawnie zapisuje plik
            p.getOutputStream().flush();
            if (!p.waitFor(5, TimeUnit.SECONDS)) p.destroy();
            say("Zapisano: " + output);
        } catch (Exception e) {
            p.destroy();
        }
    }

    private static void say(String text) {
        var player = MinecraftClient.getInstance().player;
        if (player != null) player.sendMessage(Text.literal(text), false);
    }
}
