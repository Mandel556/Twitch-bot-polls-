package com.example.MyTwitchBot;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
		"poll-bot.open-browser=false",
		"poll-bot.settings-file=target/test-settings/settings.properties"
})
@AutoConfigureMockMvc
class MyTwitchBotApplicationTests {

	@Autowired
	MockMvc mvc;

	@Test
	void homeSendsNewUsersToSetup() throws Exception {
		mvc.perform(get("/")).andExpect(redirectedUrl("/setup"));
	}

	@Test
	void pollCanBeRunFromTheControlPanel() throws Exception {
		mvc.perform(post("/api/poll/start").header("Host", "localhost:8080").contentType(MediaType.APPLICATION_JSON)
						.content("{\"question\":\"Best?\",\"options\":[\"a\",\"b\"],\"durationSeconds\":0}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.active").value(true));
		mvc.perform(post("/api/poll/end").header("Host", "localhost:8080"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.active").value(false));
		mvc.perform(post("/api/poll/clear").header("Host", "localhost:8080"))
				.andExpect(jsonPath("$.hasPoll").value(false));
	}

	@Test
	void otherWebsitesCannotControlTheBot() throws Exception {
		mvc.perform(post("/api/setup/logout").header("Host", "localhost:8080").header("Origin", "https://evil.example"))
				.andExpect(status().isForbidden());
		mvc.perform(post("/api/setup/logout").header("Host", "evil.example"))
				.andExpect(status().isForbidden());
	}
}
