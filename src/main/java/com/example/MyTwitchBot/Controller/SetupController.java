package com.example.MyTwitchBot.Controller;

import com.example.MyTwitchBot.Service.SettingsStore;
import com.example.MyTwitchBot.Service.TwitchBotService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Backs the setup page: connecting a Twitch account and choosing a channel. */
@RestController
@RequestMapping("/api/setup")
public class SetupController {

    private static final Pattern CLIENT_ID = Pattern.compile("^[a-z0-9]{20,40}$");

    private final SettingsStore settings;
    private final TwitchBotService bot;
    private final int port;

    public SetupController(SettingsStore settings, TwitchBotService bot, @Value("${server.port:8080}") int port) {
        this.settings = settings;
        this.bot = bot;
        this.port = port;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("configured", settings.isConfigured());
        s.put("status", bot.getStatus());
        s.put("statusMessage", bot.getStatusMessage());
        s.put("login", settings.get(SettingsStore.LOGIN));
        s.put("channel", settings.get(SettingsStore.CHANNEL));
        s.put("clientId", settings.getClientId());
        s.put("hasBuiltInClientId", settings.hasBuiltInClientId());
        s.put("redirectUri", "http://localhost:" + port + "/auth/callback");
        s.put("overlayUrl", "http://localhost:" + port + "/overlay");
        return s;
    }

    public record ClientIdRequest(String clientId) { }

    @PostMapping("/client-id")
    public ResponseEntity<?> saveClientId(@RequestBody ClientIdRequest req) {
        String id = req.clientId() == null ? "" : req.clientId().trim();
        if (!CLIENT_ID.matcher(id).matches()) {
            return error("That doesn't look like a Client ID. It's a long code of lowercase letters and numbers.");
        }
        settings.set(SettingsStore.CLIENT_ID, id);
        return ResponseEntity.ok(status());
    }

    public record TokenRequest(String accessToken) { }

    /** Receives the login from Twitch (via the /auth/callback page), checks it, saves it and connects. */
    @PostMapping("/token")
    public ResponseEntity<?> saveToken(@RequestBody TokenRequest req) {
        String token = req.accessToken() == null ? "" : req.accessToken().trim();
        if (token.isEmpty()) return error("Twitch didn't send a login. Please try again.");
        TwitchBotService.TokenInfo info;
        try {
            info = bot.validateToken(token);
        } catch (Exception e) {
            return error("Couldn't reach Twitch to check your login: " + e.getMessage());
        }
        if (info == null) return error("Twitch says this login isn't valid. Please try again.");
        if (!info.scopes().contains("chat:read") || !info.scopes().contains("chat:edit")) {
            return error("The bot needs permission to read and send chat messages. Please try again and accept.");
        }
        String previousLogin = settings.get(SettingsStore.LOGIN);
        settings.set(SettingsStore.CLIENT_ID, info.clientId());
        settings.set(SettingsStore.ACCESS_TOKEN, token);
        settings.set(SettingsStore.LOGIN, info.login());
        // Default to the streamer's own channel; keep a custom channel when re-logging into the same account.
        if (settings.get(SettingsStore.CHANNEL).isBlank() || !info.login().equalsIgnoreCase(previousLogin)) {
            settings.set(SettingsStore.CHANNEL, info.login());
        }
        new Thread(bot::reconnect, "twitch-connect").start();
        return ResponseEntity.ok(status());
    }

    public record ChannelRequest(String channel) { }

    @PostMapping("/channel")
    public ResponseEntity<?> saveChannel(@RequestBody ChannelRequest req) {
        String channel = req.channel() == null ? "" : req.channel().trim().replaceFirst("^#", "")
                .replaceFirst("^(https?://)?(www\\.)?twitch\\.tv/", "").replaceAll("/.*$", "");
        if (!TwitchBotService.isValidChannelName(channel)) {
            return error("That isn't a valid Twitch channel name.");
        }
        settings.set(SettingsStore.CHANNEL, channel.toLowerCase());
        new Thread(bot::reconnect, "twitch-connect").start();
        return ResponseEntity.ok(status());
    }

    @PostMapping("/reconnect")
    public Map<String, Object> reconnect() {
        new Thread(bot::reconnect, "twitch-connect").start();
        return status();
    }

    @PostMapping("/logout")
    public Map<String, Object> logout() {
        bot.disconnect();
        settings.clearLogin();
        return status();
    }

    private static ResponseEntity<Map<String, String>> error(String message) {
        return ResponseEntity.badRequest().body(Map.of("error", message));
    }
}
