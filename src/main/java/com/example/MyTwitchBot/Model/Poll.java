package com.example.MyTwitchBot.Model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class Poll {
    private final String id = UUID.randomUUID().toString();
    private final String question;
    private final List<String> options;
    private final long startedAt = System.currentTimeMillis();
    /** When the poll closes by itself, or 0 for "only when ended manually". */
    private final long endsAt;
    private volatile boolean active = true;
    private volatile long endedAt = 0;
    private final Map<String, String> votes = new ConcurrentHashMap<>();

    public Poll(String question, List<String> options, int durationSeconds) {
        this.question = question;
        this.options = Collections.unmodifiableList(new ArrayList<>(options));
        this.endsAt = durationSeconds > 0 ? startedAt + durationSeconds * 1000L : 0;
    }

    public String getId() { return id; }
    public String getQuestion() { return question; }
    public List<String> getOptions() { return options; }
    public boolean isActive() { return active; }
    public long getStartedAt() { return startedAt; }
    public long getEndsAt() { return endsAt; }
    public long getEndedAt() { return endedAt; }
    public int getTotalVotes() { return votes.size(); }

    public void end() {
        if (active) {
            active = false;
            endedAt = System.currentTimeMillis();
        }
    }

    /** Returns the option matching the chat message (case-insensitive), or null. */
    public String matchOption(String message) {
        String clean = message.trim();
        for (String option : options) {
            if (option.equalsIgnoreCase(clean)) return option;
        }
        // Also accept the option number, e.g. "1" or "2"
        try {
            int n = Integer.parseInt(clean);
            if (n >= 1 && n <= options.size()) return options.get(n - 1);
        } catch (NumberFormatException ignored) {
        }
        return null;
    }

    /** Records (or changes) a user's vote. Returns the previous vote, or null. */
    public String recordVote(String username, String option) {
        return votes.put(username.toLowerCase(), option);
    }

    /** Vote counts per option, in the order the options were given. */
    public Map<String, Integer> getResults() {
        Map<String, Integer> results = new LinkedHashMap<>();
        for (String option : options) results.put(option, 0);
        for (String vote : votes.values()) results.merge(vote, 1, Integer::sum);
        return results;
    }

    /** The winning option(s); several when tied, empty when nobody voted. */
    public List<String> getWinners() {
        Map<String, Integer> results = getResults();
        int max = results.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        List<String> winners = new ArrayList<>();
        if (max == 0) return winners;
        results.forEach((option, count) -> {
            if (count == max) winners.add(option);
        });
        return winners;
    }
}
