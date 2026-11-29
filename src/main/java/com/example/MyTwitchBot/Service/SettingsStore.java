package com.example.MyTwitchBot.Service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Saves the streamer's settings (Twitch login, channel, ...) to a small file in their
 * home folder, so nobody ever has to edit a config file by hand. The file lives at
 * ~/.twitch-poll-bot/settings.properties unless overridden with poll-bot.settings-file.
 */
@Component
public class SettingsStore {

    public static final String CLIENT_ID = "clientId";
    public static final String ACCESS_TOKEN = "accessToken";
    public static final String LOGIN = "login";
    public static final String CHANNEL = "channel";

    private final Path file;
    private final String builtInClientId;
    private final Properties props = new Properties();

    public SettingsStore(@Value("${poll-bot.settings-file:}") String settingsFile,
                         @Value("${twitch.client.id:}") String builtInClientId) {
        this.file = settingsFile.isBlank()
                ? Paths.get(System.getProperty("user.home"), ".twitch-poll-bot", "settings.properties")
                : Paths.get(settingsFile);
        this.builtInClientId = builtInClientId == null ? "" : builtInClientId.trim();
        load();
    }

    private synchronized void load() {
        if (!Files.exists(file)) return;
        try (InputStream in = Files.newInputStream(file)) {
            props.load(in);
        } catch (IOException e) {
            System.err.println("Could not read settings file " + file + ": " + e.getMessage());
        }
    }

    private synchronized void save() {
        try {
            Files.createDirectories(file.getParent());
            try (OutputStream out = Files.newOutputStream(file)) {
                props.store(out, "Twitch Poll Bot settings - managed by the app, no need to edit");
            }
            restrictPermissions();
        } catch (IOException e) {
            throw new IllegalStateException("Could not save settings to " + file + ": " + e.getMessage(), e);
        }
    }

    private void restrictPermissions() {
        // The file holds a Twitch token: make it readable by the current user only where supported.
        try {
            Files.setPosixFilePermissions(file, java.nio.file.attribute.PosixFilePermissions.fromString("rw-------"));
        } catch (UnsupportedOperationException | IOException ignored) {
            // Windows: the user's home folder is already private.
        }
    }

    public synchronized String get(String key) {
        String v = props.getProperty(key);
        return v == null ? "" : v;
    }

    public synchronized void set(String key, String value) {
        if (value == null || value.isBlank()) props.remove(key);
        else props.setProperty(key, value.trim());
        save();
    }

    /** Client ID saved by the user, falling back to the one shipped with the app. */
    public String getClientId() {
        String saved = get(CLIENT_ID);
        if (!saved.isBlank()) return saved;
        return isPlaceholder(builtInClientId) ? "" : builtInClientId;
    }

    public boolean hasBuiltInClientId() {
        return !isPlaceholder(builtInClientId);
    }

    private static boolean isPlaceholder(String v) {
        return v.isBlank() || v.equals("default_value") || v.startsWith("your_");
    }

    public boolean isConfigured() {
        return !getClientId().isBlank() && !get(ACCESS_TOKEN).isBlank() && !get(CHANNEL).isBlank();
    }

    public synchronized void clearLogin() {
        props.remove(ACCESS_TOKEN);
        props.remove(LOGIN);
        props.remove(CHANNEL);
        save();
    }

    public Path getFile() {
        return file;
    }
}
