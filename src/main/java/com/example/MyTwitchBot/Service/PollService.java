package com.example.MyTwitchBot.Service;

import com.example.MyTwitchBot.Model.Poll;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Holds the current poll and its rules. Used by both chat commands and the control panel. */
@Service
public class PollService {

    public static final int MAX_OPTIONS = 10;

    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "poll-timer");
        t.setDaemon(true);
        return t;
    });

    private Poll currentPoll;
    private ScheduledFuture<?> autoEnd;
    private volatile Consumer<String> announcer = msg -> { };

    /** Where poll announcements go (Twitch chat once connected). */
    public void setAnnouncer(Consumer<String> announcer) {
        this.announcer = announcer;
    }

    /** The current poll, or the last finished one (shown as final results), or null. */
    public synchronized Poll getCurrentPoll() {
        return currentPoll;
    }

    public synchronized boolean hasActivePoll() {
        return currentPoll != null && currentPoll.isActive();
    }

    public synchronized Poll startPoll(String question, List<String> rawOptions, int durationSeconds) {
        if (hasActivePoll()) {
            throw new IllegalStateException("A poll is already running. End it first.");
        }
        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException("Please enter a question.");
        }
        // Votes ignore upper/lower case, so "Yes" and "yes" count as the same answer.
        List<String> options = new ArrayList<>();
        LinkedHashSet<String> seen = new LinkedHashSet<>();
        for (String o : rawOptions == null ? List.<String>of() : rawOptions) {
            if (o != null && !o.isBlank() && seen.add(o.trim().toLowerCase())) options.add(o.trim());
        }
        if (options.size() < 2) {
            throw new IllegalArgumentException("Please enter at least 2 different answers.");
        }
        if (options.size() > MAX_OPTIONS) {
            throw new IllegalArgumentException("A poll can have at most " + MAX_OPTIONS + " answers.");
        }
        if (durationSeconds < 0 || durationSeconds > 3600) {
            throw new IllegalArgumentException("The timer must be between 0 and 60 minutes.");
        }

        currentPoll = new Poll(question.trim(), options, durationSeconds);
        if (durationSeconds > 0) {
            Poll scheduled = currentPoll;
            autoEnd = timer.schedule(() -> endPollIfCurrent(scheduled), durationSeconds, TimeUnit.SECONDS);
        }

        StringBuilder msg = new StringBuilder("📊 POLL: ").append(currentPoll.getQuestion()).append(" | Vote by typing: ");
        List<String> opts = currentPoll.getOptions();
        for (int i = 0; i < opts.size(); i++) {
            if (i > 0) msg.append(", ");
            msg.append(opts.get(i)).append(" (or ").append(i + 1).append(")");
        }
        if (durationSeconds > 0) msg.append(" | ⏱️ ").append(formatDuration(durationSeconds));
        announce(msg.toString());
        System.out.println("✅ Poll started: " + currentPoll.getQuestion() + " " + opts);
        return currentPoll;
    }

    private synchronized void endPollIfCurrent(Poll poll) {
        if (currentPoll == poll && poll.isActive()) endPoll();
    }

    public synchronized Poll endPoll() {
        if (!hasActivePoll()) {
            throw new IllegalStateException("There is no poll running.");
        }
        if (autoEnd != null) {
            autoEnd.cancel(false);
            autoEnd = null;
        }
        currentPoll.end();
        announce(resultsMessage(currentPoll));
        System.out.println("🏁 Poll ended");
        return currentPoll;
    }

    /** Removes the finished poll from the overlay. */
    public synchronized void clearPoll() {
        if (hasActivePoll()) endPoll();
        currentPoll = null;
    }

    /** Called for every chat message. Returns true if it counted as a vote. */
    public boolean handleChatVote(String username, String message) {
        Poll poll;
        synchronized (this) {
            poll = currentPoll;
        }
        if (poll == null || !poll.isActive()) return false;
        String option = poll.matchOption(message);
        if (option == null) return false;
        String previous = poll.recordVote(username, option);
        if (previous == null) System.out.println("🗳️ " + username + " voted for: " + option);
        else if (!previous.equals(option)) System.out.println("🔄 " + username + " changed vote: " + previous + " -> " + option);
        return true;
    }

    private String resultsMessage(Poll poll) {
        int total = poll.getTotalVotes();
        StringBuilder msg = new StringBuilder("📊 RESULTS: ").append(poll.getQuestion()).append(" → ");
        for (Map.Entry<String, Integer> e : poll.getResults().entrySet()) {
            double pct = total > 0 ? e.getValue() * 100.0 / total : 0;
            msg.append(e.getKey()).append(": ").append(e.getValue())
                    .append(String.format(" (%.0f%%) | ", pct));
        }
        List<String> winners = poll.getWinners();
        if (winners.isEmpty()) msg.append("No votes 😢");
        else if (winners.size() == 1) msg.append("🏆 Winner: ").append(winners.get(0));
        else msg.append("🤝 Tie: ").append(String.join(", ", winners));
        msg.append(" (").append(total).append(total == 1 ? " vote)" : " votes)");
        return msg.toString();
    }

    private void announce(String message) {
        try {
            announcer.accept(message);
        } catch (Exception e) {
            System.err.println("Could not send chat message: " + e.getMessage());
        }
    }

    private static String formatDuration(int seconds) {
        if (seconds < 60) return seconds + "s";
        int m = seconds / 60, s = seconds % 60;
        return s == 0 ? m + " min" : m + " min " + s + "s";
    }

    @PreDestroy
    void shutdown() {
        timer.shutdownNow();
    }
}
