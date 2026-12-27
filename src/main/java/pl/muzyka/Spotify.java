package pl.muzyka;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.regex.*;

/** Czyta, co gra w aplikacji Spotify na tym komputerze (Linux, MPRIS). Bez logowania. */
public class Spotify {
    private static volatile Thread thread;
    private static volatile double base = -1;
    private static volatile long stamp;
    private static volatile boolean playing;

    static double position() {
        if (base < 0) return -1;
        return playing ? base + (System.nanoTime() - stamp) / 1e9 : base;
    }

    static void tick() {
        if (Mod.config.spotify && thread == null) {
            Player.stop();
            thread = new Thread(Spotify::run, "muzyka-spotify");
            thread.setDaemon(true);
            thread.start();
        }
    }

    private static void run() {
        String last = "";
        while (Mod.config.spotify) {
            try {
                String state = get("PlaybackStatus");
                String data = get("Metadata");
                String title = first(data, "\"xesam:title\"\\s+variant\\s+string \"(.*)\"");
                String artist = first(data, "\"xesam:artist\"\\s+variant\\s+array \\[\\s+string \"(.*)\"");
                if (title.isEmpty()) {
                    base = -1;
                    Player.status = "Włącz piosenkę w aplikacji Spotify";
                } else {
                    String song = artist + " - " + title;
                    double now = position();
                    if (!song.equals(last)) now = 0;
                    // niektóre wersje Spotify zawsze zwracają 0, wtedy liczymy czas sami
                    String reported = first(get("Position"), "int64 (\\d+)");
                    if (!reported.isEmpty() && Long.parseLong(reported) > 0) now = Long.parseLong(reported) / 1e6;
                    base = Math.max(0, now);
                    stamp = System.nanoTime();
                    playing = state.contains("\"Playing\"");
                    Player.status = "Gra: " + song;
                    if (!song.equals(last)) {
                        last = song;
                        String length = first(data, "\"mpris:length\"\\s+variant\\s+u?int64 (\\d+)");
                        Lyrics.song = artist + " " + title;
                        Lyrics.load(song, length.isEmpty() ? 0 : Long.parseLong(length) / 1e6, "", Player.tool("yt-dlp"));
                    }
                }
                Thread.sleep(1000);
            } catch (Exception e) {
                base = -1;
                Player.status = "Błąd: nie widzę aplikacji Spotify";
                try { Thread.sleep(2000); } catch (InterruptedException ignored) { break; }
            }
        }
        base = -1;
        if (Player.playing.isEmpty()) {
            Lyrics.lines = java.util.List.of();
            Player.status = "";
        }
        thread = null;
    }

    private static String get(String property) throws Exception {
        var process = new ProcessBuilder("dbus-send", "--print-reply", "--dest=org.mpris.MediaPlayer2.spotify",
                "/org/mpris/MediaPlayer2", "org.freedesktop.DBus.Properties.Get",
                "string:org.mpris.MediaPlayer2.Player", "string:" + property)
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        String out = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (!process.waitFor(3, TimeUnit.SECONDS) || process.exitValue() != 0) throw new Exception("brak Spotify");
        return out;
    }

    private static String first(String text, String regex) {
        Matcher m = Pattern.compile(regex).matcher(text);
        return m.find() ? m.group(1) : "";
    }
}
