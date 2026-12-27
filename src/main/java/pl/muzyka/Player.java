package pl.muzyka;

import javax.sound.sampled.*;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;

public class Player {
    public static volatile String status = "";
    public static volatile int volume = 70;
    private static volatile int session = 0;
    private static volatile SourceDataLine line;
    private static volatile List<Process> processes;
    private static volatile float tempo = 1f;
    private static volatile boolean paused;
    static volatile float level; // głośność fragmentu, dla equalizera
    static volatile String playing = ""; // link, który teraz gra

    /** Menu Escape zatrzymuje muzykę razem z napisami. */
    static synchronized void setPaused(boolean value) {
        if (value == paused) return;
        paused = value;
        if (line != null) {
            if (value) line.stop();
            else line.start();
        }
    }

    /** Pozycja w utworze w sekundach, -1 gdy nic nie gra. */
    static double position() {
        if (Mod.config.spotify) return Spotify.position();
        SourceDataLine l = line;
        return l == null ? -1 : l.getMicrosecondPosition() / 1e6 * tempo;
    }

    static synchronized void stop() {
        session++;
        if (processes != null) processes.forEach(Process::destroyForcibly);
        processes = null;
        if (line != null) { line.stop(); line.flush(); line.close(); }
        line = null;
        status = "";
        playing = "";
    }

    static synchronized void play(String input, String query, float speed) {
        // bez "http" traktujemy wpis jako nazwę piosenki
        String link = input.startsWith("http") ? input : "ytsearch1:" + input;
        stop();
        Mod.config.spotify = false;
        playing = link;
        int id = session;
        Thread t = new Thread(() -> run(id, link, query, speed), "muzyka");
        t.setDaemon(true);
        t.start();
    }

    static String tool(String name) {
        for (String n : new String[]{name + ".exe", name}) {
            Path p = Config.dir.resolve(n);
            if (Files.isRegularFile(p)) return p.toAbsolutePath().toString();
        }
        return name;
    }

    static volatile float duck = 1f;
    static volatile boolean muffled;

    private static void run(int id, String link, String query, float speed) {
        try {
            status = "Ładowanie...";
            Process info = new ProcessBuilder(tool("yt-dlp"), "--no-playlist", "--encoding", "utf-8",
                    "--print", "%(title)s", "--print", "%(duration)s",
                    "--print", "%(artist|)s", "--print", "%(track|)s", "--", link)
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            String[] out = new String(info.getInputStream().readAllBytes(), StandardCharsets.UTF_8).split("\\R");
            if (info.waitFor() != 0) throw new Exception("yt-dlp nie otworzył linku");
            double duration = 0;
            try { duration = Double.parseDouble(out[1]); } catch (Exception ignored) {}
            if (id != session) return;
            String song = out.length > 3 && !out[2].isBlank() && !out[3].isBlank() ? out[2] + " " + out[3] : "";
            Lyrics.song = song;
            Lyrics.load(query.isBlank() ? out[0] : query, duration, link, tool("yt-dlp"));

            var download = new ProcessBuilder(tool("yt-dlp"), "--no-playlist", "-q", "-f", "bestaudio/best", "-o", "-", "--", link)
                    .redirectError(ProcessBuilder.Redirect.DISCARD);
            var decode = new ProcessBuilder(tool("ffmpeg"), "-loglevel", "quiet", "-i", "pipe:0", "-vn",
                    "-af", "atempo=" + speed, "-f", "s16le", "-ac", "2", "-ar", "44100", "pipe:1")
                    .redirectError(ProcessBuilder.Redirect.DISCARD);
            AudioFormat format = new AudioFormat(44100, 16, 2, true, false);
            SourceDataLine l = AudioSystem.getSourceDataLine(format);
            l.open(format, 44100);
            List<Process> ps;
            synchronized (Player.class) {
                if (id != session) { l.close(); return; }
                ps = ProcessBuilder.startPipeline(List.of(download, decode));
                processes = ps;
                tempo = speed;
                line = l;
                paused = false;
                l.start();
            }
            InputStream in = ps.get(1).getInputStream();
            byte[] buf = new byte[4096];
            int n;
            boolean any = false;
            float[] low = new float[2];
            while (id == session && (n = in.readNBytes(buf, 0, buf.length)) > 0) {
                float v = volume / 100f * duck;
                long sum = 0;
                for (int i = 0; i + 1 < n; i += 2)
                    sum += Math.abs((short) ((buf[i] & 0xff) | (buf[i + 1] << 8)));
                level = sum / (float) Math.max(1, n / 2) / 8000f;
                for (int i = 0; i + 1 < n; i += 2) {
                    short s = (short) ((buf[i] & 0xff) | (buf[i + 1] << 8));
                    int c = (i / 2) & 1;
                    low[c] += 0.1f * (s - low[c]); // filtr dolnoprzepustowy
                    float mixed = muffled ? low[c] : s + low[c] * 0.6f * Extras.data.bass;
                    int o = (int) Math.max(-32768, Math.min(32767, mixed * v));
                    buf[i] = (byte) o;
                    buf[i + 1] = (byte) (o >> 8);
                }
                // zatrzymana linia może przyjąć tylko część danych: reszty nie gubimy
                for (int off = 0, len = n - n % 4; off < len && id == session; ) {
                    int written = l.write(buf, off, len - off);
                    off += written;
                    if (written == 0) Thread.sleep(10);
                }
                if (!any) { any = true; status = "Gra: " + out[0]; }
            }
            if (id != session) return;
            if (!any) throw new Exception("brak dźwięku z linku");
            while (paused && id == session) Thread.sleep(50);
            l.drain();
            stop();
        } catch (Exception e) {
            if (id == session) { stop(); status = "Błąd: " + e.getMessage(); }
        }
    }
}
