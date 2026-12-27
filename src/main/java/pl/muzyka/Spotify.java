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

    private record Track(String artist, String title, double length, double position, boolean playing) {}

    private static void run() {
        String last = "";
        while (Mod.config.spotify) {
            boolean web = SpotifyApi.loggedIn();
            try {
                Track track = web ? fromWeb() : fromApp();
                if (track == null) {
                    base = -1;
                    Player.status = "Włącz piosenkę w Spotify";
                } else {
                    String song = track.artist() + " - " + track.title();
                    double now = song.equals(last) ? position() : 0;
                    if (track.position() >= 0) now = track.position();
                    base = Math.max(0, now);
                    stamp = System.nanoTime();
                    playing = track.playing();
                    Player.status = "Gra: " + song;
                    if (!song.equals(last)) {
                        last = song;
                        Lyrics.song = track.artist() + " " + track.title();
                        Lyrics.load(song, track.length(), "", Player.tool("yt-dlp"));
                    }
                }
                Thread.sleep(web ? 2000 : 1000);
            } catch (Exception e) {
                base = -1;
                Player.status = web ? "Błąd: " + e.getMessage() : "Błąd: nie widzę aplikacji Spotify";
                try { Thread.sleep(3000); } catch (InterruptedException ignored) { break; }
            }
        }
        base = -1;
        if (Player.playing.isEmpty()) {
            Lyrics.lines = java.util.List.of();
            Player.status = "";
        }
        thread = null;
    }

    private static Track fromWeb() throws Exception {
        var json = SpotifyApi.nowPlaying();
        if (json == null || !json.has("item") || json.get("item").isJsonNull()) return null;
        var item = json.getAsJsonObject("item");
        String artist = item.has("artists")
                ? item.getAsJsonArray("artists").get(0).getAsJsonObject().get("name").getAsString() : "";
        return new Track(artist, item.get("name").getAsString(), item.get("duration_ms").getAsDouble() / 1000,
                json.get("progress_ms").getAsDouble() / 1000, json.get("is_playing").getAsBoolean());
    }

    private static Track fromApp() throws Exception {
        String state = get("PlaybackStatus");
        String data = get("Metadata");
        String title = first(data, "\"xesam:title\"\\s+variant\\s+string \"(.*)\"");
        if (title.isEmpty()) return null;
        String artist = first(data, "\"xesam:artist\"\\s+variant\\s+array \\[\\s+string \"(.*)\"");
        String length = first(data, "\"mpris:length\"\\s+variant\\s+u?int64 (\\d+)");
        // niektóre wersje Spotify zawsze zwracają 0, wtedy liczymy czas sami
        String reported = first(get("Position"), "int64 (\\d+)");
        double pos = reported.isEmpty() || Long.parseLong(reported) == 0 ? -1 : Long.parseLong(reported) / 1e6;
        return new Track(artist, title, length.isEmpty() ? 0 : Long.parseLong(length) / 1e6, pos,
                state.contains("\"Playing\""));
    }

    /** Przyciski z menu: "previous", "toggle" albo "next". */
    static void control(String action) {
        Thread t = new Thread(() -> {
            try {
                if (SpotifyApi.loggedIn()) {
                    var response = switch (action) {
                        case "previous" -> SpotifyApi.send("POST", "previous");
                        case "next" -> SpotifyApi.send("POST", "next");
                        default -> SpotifyApi.send("PUT", playing ? "pause" : "play");
                    };
                    SpotifyApi.message = response.statusCode() < 300 ? "" : "Spotify odpowiada " + response.statusCode();
                } else {
                    String method = action.equals("previous") ? "Previous" : action.equals("next") ? "Next" : "PlayPause";
                    new ProcessBuilder("dbus-send", "--dest=org.mpris.MediaPlayer2.spotify",
                            "/org/mpris/MediaPlayer2", "org.mpris.MediaPlayer2.Player." + method).start();
                }
            } catch (Exception e) {
                SpotifyApi.message = "Błąd: " + e.getMessage();
            }
        });
        t.setDaemon(true);
        t.start();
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
