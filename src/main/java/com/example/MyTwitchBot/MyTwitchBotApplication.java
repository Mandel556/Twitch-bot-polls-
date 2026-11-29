package com.example.MyTwitchBot;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;

import java.awt.Desktop;
import java.net.URI;

@SpringBootApplication
public class MyTwitchBotApplication {

	@Value("${server.port:8080}")
	private int port;

	@Value("${poll-bot.open-browser:true}")
	private boolean openBrowser;

	public static void main(String[] args) {
		// headless(false) so we're allowed to open the user's web browser
		new SpringApplicationBuilder(MyTwitchBotApplication.class).headless(false).run(args);
	}

	@EventListener(ApplicationReadyEvent.class)
	public void onReady() {
		String url = "http://localhost:" + port + "/";
		System.out.println();
		System.out.println("==============================================================");
		System.out.println("  Twitch Poll Bot is running!");
		System.out.println("  Control panel:  " + url);
		System.out.println("  Keep this window open while you stream. Close it to stop the bot.");
		System.out.println("==============================================================");
		System.out.println();
		if (openBrowser) openInBrowser(url);
	}

	private static void openInBrowser(String url) {
		try {
			if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
				Desktop.getDesktop().browse(new URI(url));
				return;
			}
			String os = System.getProperty("os.name").toLowerCase();
			if (os.contains("win")) new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", url).start();
			else if (os.contains("mac")) new ProcessBuilder("open", url).start();
			else new ProcessBuilder("xdg-open", url).start();
		} catch (Exception e) {
			System.out.println("Open this address in your browser: " + url);
		}
	}
}
