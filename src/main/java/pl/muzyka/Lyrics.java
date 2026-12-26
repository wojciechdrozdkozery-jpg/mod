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
    private static final Pattern LRC = Pattern.compile("\\[(\\d+):(\\d+(?:\\.\\d+)?)\\](.*)");

    static void load(String title, double duration) {
        lines = List.of();
        status = "Szukam napisów...";
        try {
            String q = title.replaceAll("\\([^)]*\\)|\\[[^\\]]*\\]", " ")
                    .replaceAll("(?i)official|music video|lyrics|audio|\\|", " ").replace(" - ", " ").trim();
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
                if (diff < bestDiff) { bestDiff = diff; best = o.get("syncedLyrics").getAsString(); }
            }
            List<Line> result = new ArrayList<>();
            if (best != null) for (String s : best.split("\n")) {
                Matcher m = LRC.matcher(s.trim());
                if (m.matches()) result.add(new Line(
                        Integer.parseInt(m.group(1)) * 60 + Double.parseDouble(m.group(2)), m.group(3).trim()));
            }
            lines = result;
            status = result.isEmpty() ? "Brak napisów - wpisz: wykonawca tytuł" : "";
        } catch (Exception e) {
            status = "Nie udało się pobrać napisów";
        }
    }
}
