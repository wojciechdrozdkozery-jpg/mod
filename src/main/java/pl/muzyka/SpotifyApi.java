package pl.muzyka;

import com.google.gson.*;
import net.minecraft.util.Util;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.time.Duration;
import java.util.Base64;

/** Logowanie do Spotify w przeglądarce (PKCE). Mod nie widzi hasła. */
public class SpotifyApi {
    private static final String REDIRECT = "http://127.0.0.1:8888/callback";
    static volatile String message = "";
    private static volatile String access;
    private static volatile long expires;
    private static volatile boolean waiting;

    private static Path file() { return Config.dir.resolve("spotify-token.txt"); }

    static boolean loggedIn() { return Files.isRegularFile(file()); }

    static void logout() {
        access = null;
        try { Files.deleteIfExists(file()); } catch (IOException ignored) {}
        message = "Wylogowano";
    }

    static void login(String clientId) {
        if (clientId.isBlank()) { message = "Najpierw wklej Client ID"; return; }
        if (waiting) return;
        waiting = true;
        Thread t = new Thread(() -> {
            try (var server = new ServerSocket(8888, 5, InetAddress.getByName("127.0.0.1"))) {
                server.setSoTimeout(180000);
                String verifier = random(64), state = random(12);
                String challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(
                        MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
                message = "Zaloguj się w przeglądarce";
                Util.getOperatingSystem().open(URI.create("https://accounts.spotify.com/authorize?response_type=code"
                        + "&client_id=" + encode(clientId) + "&redirect_uri=" + encode(REDIRECT) + "&state=" + state
                        + "&scope=" + encode("user-read-currently-playing user-read-playback-state user-modify-playback-state")
                        + "&code_challenge_method=S256&code_challenge=" + challenge));
                String code = null;
                while (code == null) {
                    try (var socket = server.accept()) {
                        socket.setSoTimeout(5000);
                        String request = new BufferedReader(new InputStreamReader(socket.getInputStream())).readLine();
                        boolean ok = request != null && request.contains("/callback?")
                                && request.contains("state=" + state);
                        if (ok) {
                            for (String part : request.split(" ")[1].split("\\?")[1].split("&"))
                                if (part.startsWith("code=")) code = part.substring(5);
                        }
                        socket.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Type: text/plain; charset=utf-8\r\n"
                                + "Connection: close\r\n\r\n" + (code != null ? "Gotowe, wróć do gry." : "Nie udało się."))
                                .getBytes(StandardCharsets.UTF_8));
                        if (ok && code == null) throw new Exception("odmowa logowania");
                    }
                }
                token("grant_type=authorization_code&code=" + encode(code) + "&redirect_uri=" + encode(REDIRECT)
                        + "&client_id=" + encode(clientId) + "&code_verifier=" + verifier);
                Mod.config.spotify = true;
                message = "Połączono ze Spotify";
            } catch (Exception e) {
                message = "Błąd logowania: " + e.getMessage();
            }
            waiting = false;
        }, "muzyka-spotify-login");
        t.setDaemon(true);
        t.start();
    }

    /** Odpowiedź o tym, co gra, albo null gdy nic. */
    static JsonObject nowPlaying() throws Exception {
        var response = send("GET", "currently-playing");
        if (response.statusCode() == 204) return null;
        if (response.statusCode() != 200) throw new Exception("Spotify odpowiada " + response.statusCode());
        return JsonParser.parseString(response.body()).getAsJsonObject();
    }

    static HttpResponse<String> send(String method, String path) throws Exception {
        if (access == null || System.currentTimeMillis() > expires)
            token("grant_type=refresh_token&refresh_token=" + encode(Files.readString(file()).trim())
                    + "&client_id=" + encode(Mod.config.clientId));
        var request = HttpRequest.newBuilder(URI.create("https://api.spotify.com/v1/me/player/" + path))
                .header("Authorization", "Bearer " + access).timeout(Duration.ofSeconds(10))
                .method(method, HttpRequest.BodyPublishers.noBody()).build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static synchronized void token(String form) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("https://accounts.spotify.com/api/token"))
                .header("Content-Type", "application/x-www-form-urlencoded").timeout(Duration.ofSeconds(10))
                .POST(HttpRequest.BodyPublishers.ofString(form)).build();
        var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new Exception("zaloguj się ponownie (" + response.statusCode() + ")");
        var json = JsonParser.parseString(response.body()).getAsJsonObject();
        access = json.get("access_token").getAsString();
        expires = System.currentTimeMillis() + (json.get("expires_in").getAsLong() - 60) * 1000;
        if (json.has("refresh_token")) Files.writeString(file(), json.get("refresh_token").getAsString());
    }

    private static String random(int bytes) {
        byte[] data = new byte[bytes];
        new SecureRandom().nextBytes(data);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(data);
    }

    private static String encode(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }
}
