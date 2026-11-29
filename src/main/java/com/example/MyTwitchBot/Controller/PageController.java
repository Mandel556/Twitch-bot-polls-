package com.example.MyTwitchBot.Controller;

import com.example.MyTwitchBot.Service.SettingsStore;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Friendly URLs for the pages. */
@Controller
public class PageController {

    private final SettingsStore settings;

    public PageController(SettingsStore settings) {
        this.settings = settings;
    }

    @GetMapping("/")
    public String home() {
        return settings.isConfigured() ? "redirect:/dashboard" : "redirect:/setup";
    }

    @GetMapping("/setup")
    public String setup() {
        return "forward:/setup.html";
    }

    @GetMapping("/dashboard")
    public String dashboard() {
        return "forward:/dashboard.html";
    }

    @GetMapping("/overlay")
    public String overlay() {
        return "forward:/overlay.html";
    }

    @GetMapping("/auth/callback")
    public String authCallback() {
        return "forward:/auth-callback.html";
    }
}
