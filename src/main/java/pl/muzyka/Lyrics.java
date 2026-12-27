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
    static volatile String title = "";
    static volatile double duration;
    private static final Pattern LRC = Pattern.compile("\\[(\\d+):(\\d+(?:\\.\\d+)?)\\](.*)");

    static void load(String title, double duration, String link, String ytdlp) {
        lines = List.of();
        Lyrics.title = title;
        Lyrics.duration = duration;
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
            if (result.isEmpty()) result = subtitles(link, ytdlp);
            lines = merge(result);
            status = result.isEmpty() ? "Nie znaleziono napisów" : "";
        } catch (Exception e) {
            lines = merge(subtitles(link, ytdlp));
            status = lines.isEmpty() ? "Nie udało się pobrać napisów" : "";
        }
    }

    /** Bardzo krótkie linijki łączy z następną, żeby napisy nie migały. */
    private static List<Line> merge(List<Line> in) {
        List<Line> out = new ArrayList<>();
        for (Line l : in) {
            Line last = out.isEmpty() ? null : out.get(out.size() - 1);
            if (last != null && !last.text().isBlank() && !l.text().isBlank() && l.time() - last.time() < 1.8
                    && (last.text() + " " + l.text()).split("\\s+").length <= 9)
                out.set(out.size() - 1, new Line(last.time(), last.text() + " " + l.text()));
            else out.add(l);
        }
        return out;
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

    /** Napisy z filmu (YouTube): najpierw dodane przez autora, potem automatyczne. */
    private static List<Line> subtitles(String link, String ytdlp) {
        List<Line> result = download(link, ytdlp, "--write-subs", "pl,en.*");
        return result.isEmpty() ? download(link, ytdlp, "--write-auto-subs", ".*-orig") : result;
    }

    private static List<Line> download(String link, String ytdlp, String mode, String languages) {
        List<Line> result = new ArrayList<>();
        try {
            var dir = java.nio.file.Files.createTempDirectory("muzyka");
            var p = new ProcessBuilder(ytdlp, "--no-playlist", "--skip-download", mode,
                    "--sub-langs", languages, "--sub-format", "json3",
                    "-o", dir.resolve("sub").toString(), "--", link)
                    .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            if (!p.waitFor(30, java.util.concurrent.TimeUnit.SECONDS)) p.destroyForcibly();
            java.util.Optional<java.nio.file.Path> file;
            try (var files = java.nio.file.Files.list(dir)) {
                file = files.filter(x -> x.toString().endsWith(".json3")).sorted(Comparator.reverseOrder()).findFirst();
            }
            if (file.isEmpty()) return result;
            var json = JsonParser.parseString(java.nio.file.Files.readString(file.get())).getAsJsonObject();
            for (JsonElement e : json.getAsJsonArray("events")) {
                JsonObject o = e.getAsJsonObject();
                if (!o.has("segs") || !o.has("tStartMs")) continue;
                var text = new StringBuilder();
                for (JsonElement seg : o.getAsJsonArray("segs"))
                    if (seg.getAsJsonObject().has("utf8")) text.append(seg.getAsJsonObject().get("utf8").getAsString());
                String clean = text.toString().replaceAll("\\[[^\\]]*\\]|♪", " ").replaceAll("\\s+", " ").trim();
                if (!clean.isEmpty()) result.add(new Line(o.get("tStartMs").getAsDouble() / 1000, clean));
            }
        } catch (Exception ignored) {}
        return result;
    }
}
