package com.example.MyTwitchBot;

import com.example.MyTwitchBot.Model.Poll;
import com.example.MyTwitchBot.Service.PollService;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PollServiceTests {

	@Test
	void countsVotesByNameOrNumberAndLetsPeopleChangeTheirMind() {
		PollService service = new PollService();
		List<String> chat = new ArrayList<>();
		service.setAnnouncer(chat::add);
		service.startPoll("Pizza?", List.of("Cheese", "Pepperoni"), 0);

		assertTrue(service.handleChatVote("alice", "cheese"));
		assertTrue(service.handleChatVote("bob", "2"));
		assertTrue(service.handleChatVote("alice", "Pepperoni"));
		assertFalse(service.handleChatVote("carol", "hello everyone"));
		assertFalse(service.handleChatVote("carol", "3"));

		Poll poll = service.endPoll();
		assertEquals(2, poll.getTotalVotes());
		assertEquals(0, poll.getResults().get("Cheese"));
		assertEquals(2, poll.getResults().get("Pepperoni"));
		assertEquals(List.of("Pepperoni"), poll.getWinners());
		assertTrue(chat.get(1).contains("Winner: Pepperoni"), chat.get(1));
		assertFalse(service.handleChatVote("dave", "cheese"), "no votes after the poll ended");
	}

	@Test
	void rejectsBadPolls() {
		PollService service = new PollService();
		assertThrows(IllegalArgumentException.class, () -> service.startPoll("", List.of("a", "b"), 0));
		assertThrows(IllegalArgumentException.class, () -> service.startPoll("Q", List.of("a", "A ", " "), 0));
		service.startPoll("Q", List.of("a", "b"), 0);
		assertThrows(IllegalStateException.class, () -> service.startPoll("Q2", List.of("a", "b"), 0));
	}

	@Test
	void timerEndsThePollByItself() throws Exception {
		PollService service = new PollService();
		service.startPoll("Q", List.of("a", "b"), 1);
		Thread.sleep(1500);
		assertFalse(service.hasActivePoll());
	}
}
