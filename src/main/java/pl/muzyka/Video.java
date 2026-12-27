package pl.muzyka;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import java.io.InputStream;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/** Obraz z filmu na ekranie, zsynchronizowany z muzyką. */
public class Video {
    private static final int W = 320, H = 180, FPS = 15;
    private static final Identifier ID = Identifier.of("muzyka", "video");
    private static final AtomicReference<byte[]> next = new AtomicReference<>();
    private static NativeImageBackedTexture texture;
    private static volatile int session = 0;
    private static String link = "";
    private static List<Process> processes;
    private static boolean ready = false;

    private static void stop() {
        session++;
        if (processes != null) processes.forEach(Process::destroyForcibly);
        processes = null;
        next.set(null);
        ready = false;
        link = "";
    }

    private static void start(String url) {
        stop();
        link = url;
        int id = session;
        try {
            var download = new ProcessBuilder(Player.tool("yt-dlp"), "--no-playlist", "-q",
                    "-f", "bv*[height<=360]/b[height<=360]/wv*", "-o", "-", "--", url)
                    .redirectError(ProcessBuilder.Redirect.DISCARD);
            var decode = new ProcessBuilder(Player.tool("ffmpeg"), "-loglevel", "quiet", "-i", "pipe:0", "-an",
                    "-vf", "scale=320:180:force_original_aspect_ratio=decrease,pad=320:180:(ow-iw)/2:(oh-ih)/2,fps=" + FPS,
                    "-f", "rawvideo", "-pix_fmt", "bgra", "pipe:1")
                    .redirectError(ProcessBuilder.Redirect.DISCARD);
            var started = ProcessBuilder.startPipeline(List.of(download, decode));
            processes = started;
            Thread t = new Thread(() -> read(id, started.get(1).getInputStream()), "muzyka-video");
            t.setDaemon(true);
            t.start();
        } catch (Exception ignored) {} // np. brak ffmpeg: błąd pokaże już odtwarzacz muzyki
    }

    private static void read(int id, InputStream in) {
        try {
            for (int n = 0; id == session; n++) {
                byte[] frame = in.readNBytes(W * H * 4);
                if (frame.length < W * H * 4) return;
                double time = (double) n / FPS;
                while (id == session && Player.position() < time) Thread.sleep(10);
                // spóźnione klatki pomijamy, żeby dogonić dźwięk
                if (id == session && Player.position() - time < 0.2) next.set(frame);
            }
        } catch (Exception ignored) {}
    }

    static void draw(DrawContext context) {
        var c = Mod.config;
        var client = MinecraftClient.getInstance();
        boolean editing = client.currentScreen instanceof DragScreen;
        boolean want = c.video != 0 && !c.spotify && Player.position() >= 0 && !Player.playing.isEmpty();
        if (want && !Player.playing.equals(link)) start(Player.playing);
        if (!want && !link.isEmpty()) stop();
        if (c.video == 0) return;

        byte[] frame = next.getAndSet(null);
        if (frame != null) {
            if (texture == null) {
                texture = new NativeImageBackedTexture("muzyka-video", W, H, false);
                client.getTextureManager().registerTexture(ID, texture);
            }
            var image = texture.getImage();
            for (int y = 0; y < H; y++)
                for (int x = 0; x < W; x++) {
                    int i = (y * W + x) * 4;
                    image.setColorArgb(x, y, 0xFF000000 | (frame[i] & 255) | (frame[i + 1] & 255) << 8
                            | (frame[i + 2] & 255) << 16);
                }
            texture.upload();
            ready = true;
        }
        if (!ready && !editing) return;

        int sw = context.getScaledWindowWidth(), sh = context.getScaledWindowHeight();
        int width = (int) (sw * c.videoSize * (c.video == 2 ? 1.8f : 1f) / c.videoDistance);
        width = Math.min(width, sw - 8);
        int height = width * H / W;
        float fx = c.video == 1 ? 1f : c.video == 2 ? 0.5f : c.videoX;
        float fy = c.video == 1 ? 0f : c.video == 2 ? 0.4f : c.videoY;
        int x = Math.max(4, Math.min(sw - width - 4, (int) (fx * sw) - width / 2));
        int y = Math.max(4, Math.min(sh - height - 4, (int) (fy * sh) - height / 2));
        context.fill(x - 2, y - 2, x + width + 2, y + height + 2, 0xFF101018);
        if (ready)
            context.drawTexture(RenderPipelines.GUI_TEXTURED, ID, x, y, 0, 0, width, height, W, H, W, H);
        else
            context.drawCenteredTextWithShadow(client.textRenderer, "Film", x + width / 2, y + height / 2 - 4, 0xFFFFFFFF);
    }
}
