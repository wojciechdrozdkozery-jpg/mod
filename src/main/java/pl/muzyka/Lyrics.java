package pl.muzyka;

import com.google.gson.*;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

public class Lyrics {
    record Line(double time, String text) {}
    static volatile List<Line> lines = List.of();
    static volatile String status = "";
    static volatile String song = "";
    private static final Pattern LRC = Pattern.compile("\\[(\\d+):(\\d+(?:\\.\\d+)?)\\](.*)");

    static void load(String title, double duration, String link, String ytdlp) {
        lines = List.of();
        status = "Szukam napisów...";
        try {
            String clean = title.replaceAll("\\([^)]*\\)|\\[[^\\]]*\\]", " ")
                    .replaceAll("(?i)official|music video|lyrics|audio|\\|", " ").trim();
            String best = null;
            if (!song.isBlank()) best = search(song, duration, 15);
            if (best == null) best = search(clean.replace(" - ", " "), duration, Double.MAX_VALUE);
            // sam fragment tytułu: tylko gdy długość utworu się zgadza
            String[] parts = clean.split(" - ");
            for (int i = parts.length - 1; i >= 0 && best == null && duration > 0; i--)
                best = search(parts[i].trim(), duration, 8);
            List<Line> result = parse(best);
            if (result.isEmpty()) result = parse(subtitles(link, ytdlp));
            lines = result;
            status = result.isEmpty() ? "Nie znaleziono napisów" : "";
        } catch (Exception e) {
            lines = parse(subtitles(link, ytdlp));
            status = lines.isEmpty() ? "Nie udało się pobrać napisów" : "";
        }
    }

    private static String search(String q, double duration, double maxDiff) throws Exception {
        if (q.isBlank()) return null;
        var request = HttpRequest.newBuilder(URI.create("https://lrclib.net/api/search?q="
                + URLEncoder.encode(q, StandardCharsets.UTF_8)))
                .header("User-Agent", "muzyka-mod/1.0").timeout(java.time.Duration.ofSeconds(15)).build();
        String body = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString()).body();
        String best = null;
        double bestDiff = Double.MAX_VALUE;
        for (JsonElement e : JsonParser.parseString(body).getAsJsonArray()) {
            JsonObject o = e.getAsJsonObject();
            if (!o.has("syncedLyrics") || o.get("syncedLyrics").isJsonNull()) continue;
            double diff = duration > 0 && !o.get("duration").isJsonNull()
                    ? Math.abs(o.get("duration").getAsDouble() - duration) : 0;
            if (diff < bestDiff && diff <= maxDiff) { bestDiff = diff; best = o.get("syncedLyrics").getAsString(); }
        }
        return best;
    }

    private static List<Line> parse(String lrc) {
        List<Line> result = new ArrayList<>();
        if (lrc != null) for (String s : lrc.split("\n")) {
            Matcher m = LRC.matcher(s.trim());
            if (m.matches()) result.add(new Line(
                    Integer.parseInt(m.group(1)) * 60 + Double.parseDouble(m.group(2)), m.group(3).trim()));
        }
        return result;
    }

    /** Napisy dodane do filmu (np. na YouTube), gdy baza LRCLIB nic nie ma. */
    private static String subtitles(String link, String ytdlp) {
        try {
            var dir = java.nio.file.Files.createTempDirectory("muzyka");
            var p = new ProcessBuilder(ytdlp, "--no-playlist", "--skip-download", "--write-subs",
                    "--sub-langs", "pl,en", "--convert-subs", "lrc",
                    "-o", dir.resolve("sub").toString(), "--", link)
                    .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            if (!p.waitFor(30, java.util.concurrent.TimeUnit.SECONDS)) p.destroyForcibly();
            try (var files = java.nio.file.Files.list(dir)) {
                var f = files.filter(x -> x.toString().endsWith(".lrc")).sorted(Comparator.reverseOrder()).findFirst();
                return f.isPresent() ? java.nio.file.Files.readString(f.get()) : null;
            }
        } catch (Exception e) {
            return null;
        }
    }
}
