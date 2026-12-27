package pl.muzyka;

import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Polskie tłumaczenie aktualnej linijki, pobierane z Tłumacza Google. */
public class Translate {
    private static final Map<String, String> cache = new ConcurrentHashMap<>();
    private static final HttpClient http = HttpClient.newHttpClient();

    private static String get(String line) {
        String lang = Extras.data.lang, key = lang + "|" + line;
        String known = cache.putIfAbsent(key, "");
        if (known != null) return known;
        var request = HttpRequest.newBuilder(URI.create(
                "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=" + lang + "&dt=t&q="
                        + URLEncoder.encode(line, StandardCharsets.UTF_8))).build();
        http.sendAsync(request, HttpResponse.BodyHandlers.ofString()).thenAccept(response -> {
            var text = new StringBuilder();
            for (var part : JsonParser.parseString(response.body()).getAsJsonArray().get(0).getAsJsonArray())
                text.append(part.getAsJsonArray().get(0).getAsString());
            cache.put(key, text.toString());
        });
        return "";
    }

    static void draw(DrawContext context) {
        double pos = Player.position();
        if (!Mod.config.translate || !Mod.config.lyrics || pos < 0) return;
        String line = "";
        for (var l : Lyrics.lines) {
            if (l.time() > pos + Mod.config.offset) break;
            line = l.text();
        }
        if (line.isBlank()) return;
        String polish = get(line);
        if (polish.isEmpty() || polish.equalsIgnoreCase(line)) return;
        var font = MinecraftClient.getInstance().textRenderer;
        context.drawCenteredTextWithShadow(font, polish, context.getScaledWindowWidth() / 2,
                context.getScaledWindowHeight() - 98, 0xFFFFFF80);
    }
}
