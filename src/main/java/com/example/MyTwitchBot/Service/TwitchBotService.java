package com.example.MyTwitchBot.Service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.philippheuer.credentialmanager.domain.OAuth2Credential;
import com.github.twitch4j.TwitchClient;
import com.github.twitch4j.TwitchClientBuilder;
import com.github.twitch4j.chat.events.channel.ChannelMessageEvent;
import com.github.twitch4j.common.enums.CommandPermission;
import jakarta.annotation.PreDestroy;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/** Connects to Twitch chat with the streamer's saved login and listens for votes and commands. */
@Service
public class TwitchBotService {

    public enum Status { NOT_SET_UP, CONNECTING, CONNECTED, LOGIN_EXPIRED, ERROR }

    /** Twitch accounts are 4-25 letters, numbers or underscores. */
    private static final java.util.regex.Pattern CHANNEL_NAME = java.util.regex.Pattern.compile("^[a-zA-Z0-9_]{3,25}$");

    private final SettingsStore settings;
    private final PollService polls;
    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    private TwitchClient client;
    private String connectedChannel;
    private volatile Status status = Status.NOT_SET_UP;
    private volatile String statusMessage = "";

    public TwitchBotService(SettingsStore settings, PollService polls) {
        this.settings = settings;
        this.polls = polls;
        polls.setAnnouncer(this::sendMessage);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void connectOnStartup() {
        if (settings.isConfigured()) {
            new Thread(this::reconnect, "twitch-connect").start();
        }
    }

    public Status getStatus() { return status; }
    public String getStatusMessage() { return statusMessage; }

    /** Facts about a Twitch login, as reported by Twitch itself. */
    public record TokenInfo(String login, String clientId, List<String> scopes) { }

    /** Asks Twitch who a token belongs to. Returns null if the token is invalid or expired. */
    public TokenInfo validateToken(String token) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create("https://id.twitch.tv/oauth2/validate"))
                .header("Authorization", "OAuth " + token)
                .timeout(Duration.ofSeconds(15))
                .GET().build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() == 401) return null;
        if (res.statusCode() != 200) {
            throw new IllegalStateException("Twitch answered with error " + res.statusCode());
        }
        JsonNode body = json.readTree(res.body());
        List<String> scopes = body.has("scopes")
                ? Arrays.asList(json.treeToValue(body.get("scopes"), String[].class))
                : List.of();
        return new TokenInfo(body.path("login").asText(), body.path("client_id").asText(), scopes);
    }

    public static boolean isValidChannelName(String name) {
        return name != null && CHANNEL_NAME.matcher(name).matches();
    }

    /** (Re)connects using the saved settings. Safe to call any time. */
    public synchronized void reconnect() {
        disconnect();
        if (!settings.isConfigured()) {
            setStatus(Status.NOT_SET_UP, "Connect your Twitch account to get started.");
            return;
        }
        String token = settings.get(SettingsStore.ACCESS_TOKEN);
        String channel = settings.get(SettingsStore.CHANNEL).toLowerCase();
        setStatus(Status.CONNECTING, "Connecting to #" + channel + "...");
        try {
            TokenInfo info = validateToken(token);
            if (info == null) {
                setStatus(Status.LOGIN_EXPIRED, "Your Twitch login expired. Click \"Reconnect with Twitch\" to log in again.");
                return;
            }
            OAuth2Credential credential = new OAuth2Credential("twitch", token);
            client = TwitchClientBuilder.builder()
                    .withClientId(settings.getClientId())
                    .withEnableChat(true)
                    .withChatAccount(credential)
                    .build();
            client.getEventManager().onEvent(ChannelMessageEvent.class, this::handleMessage);
            client.getChat().joinChannel(channel);
            connectedChannel = channel;
            setStatus(Status.CONNECTED, "Connected to #" + channel + " as " + info.login());
            sendMessage("🗳️ Poll bot is online! Mods can use !startpoll \"Question?\" answer1,answer2");
        } catch (Exception e) {
            disconnect();
            System.err.println("[Twitch] Connection problem: " + e);
            setStatus(Status.ERROR, "Couldn't reach Twitch. Check your internet connection, then click \"Try again\".");
        }
    }

    public synchronized void disconnect() {
        if (client != null) {
            try {
                client.close();
            } catch (Exception ignored) {
            }
            client = null;
        }
        connectedChannel = null;
        if (status != Status.NOT_SET_UP) setStatus(Status.NOT_SET_UP, "Disconnected.");
    }

    private void setStatus(Status s, String message) {
        status = s;
        statusMessage = message;
        System.out.println("[Twitch] " + message);
    }

    private void sendMessage(String message) {
        TwitchClient c = client;
        String channel = connectedChannel;
        if (c != null && channel != null) c.getChat().sendMessage(channel, message);
    }

    private void handleMessage(ChannelMessageEvent event) {
        String message = event.getMessage().trim();
        String username = event.getUser().getName();
        Set<CommandPermission> perms = event.getPermissions();
        boolean canManage = perms.contains(CommandPermission.BROADCASTER) || perms.contains(CommandPermission.MODERATOR);

        if (message.toLowerCase().startsWith("!startpoll")) {
            if (canManage) startPollFromChat(message.substring("!startpoll".length()).trim());
        } else if (message.equalsIgnoreCase("!endpoll")) {
            if (canManage && polls.hasActivePoll()) polls.endPoll();
        } else {
            polls.handleChatVote(username, message);
        }
    }

    /** Parses: "Question?" option1,option2,option3 */
    private void startPollFromChat(String args) {
        String usage = "❌ Usage: !startpoll \"Question?\" answer1,answer2,answer3";
        String[] parts = args.split("\"");
        if (parts.length < 3 || parts[1].isBlank() || parts[2].isBlank()) {
            sendMessage(usage);
            return;
        }
        try {
            polls.startPoll(parts[1], Arrays.asList(parts[2].split(",")), 0);
        } catch (IllegalArgumentException | IllegalStateException e) {
            sendMessage("❌ " + e.getMessage());
        }
    }

    @PreDestroy
    void shutdown() {
        disconnect();
    }
}
