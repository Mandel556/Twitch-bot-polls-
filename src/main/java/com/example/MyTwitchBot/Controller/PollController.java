package com.example.MyTwitchBot.Controller;

import com.example.MyTwitchBot.Model.Poll;
import com.example.MyTwitchBot.Service.PollService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/poll")
public class PollController {

    private final PollService polls;

    public PollController(PollService polls) {
        this.polls = polls;
    }

    @GetMapping("/current")
    public Poll getCurrentPoll() {
        return polls.getCurrentPoll();
    }

    @GetMapping("/results")
    public Map<String, Integer> getCurrentResults() {
        Poll poll = polls.getCurrentPoll();
        return poll != null ? poll.getResults() : new HashMap<>();
    }

    /** Everything the overlay and the control panel need, in one call. */
    @GetMapping("/status")
    public Map<String, Object> getPollStatus() {
        Poll poll = polls.getCurrentPoll();
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("now", System.currentTimeMillis());
        if (poll == null) {
            status.put("active", false);
            status.put("hasPoll", false);
            return status;
        }
        status.put("hasPoll", true);
        status.put("id", poll.getId());
        status.put("active", poll.isActive());
        status.put("question", poll.getQuestion());
        status.put("options", poll.getOptions());
        status.put("totalVotes", poll.getTotalVotes());
        status.put("results", poll.getResults());
        status.put("winners", poll.getWinners());
        status.put("endsAt", poll.getEndsAt());
        status.put("endedAt", poll.getEndedAt());
        return status;
    }

    public record StartRequest(String question, List<String> options, Integer durationSeconds) { }

    @PostMapping("/start")
    public ResponseEntity<?> start(@RequestBody StartRequest req) {
        try {
            int duration = req.durationSeconds() == null ? 0 : req.durationSeconds();
            polls.startPoll(req.question(), req.options(), duration);
            return ResponseEntity.ok(getPollStatus());
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/end")
    public ResponseEntity<?> end() {
        try {
            polls.endPoll();
            return ResponseEntity.ok(getPollStatus());
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/clear")
    public Map<String, Object> clear() {
        polls.clearPoll();
        return getPollStatus();
    }
}
