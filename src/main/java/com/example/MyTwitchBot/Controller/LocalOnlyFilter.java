package com.example.MyTwitchBot.Controller;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * The control panel can change the bot's Twitch login, so only accept changes that come from
 * this app's own pages - not from some other website open in the same browser.
 */
@Component
public class LocalOnlyFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        boolean changesSomething = !"GET".equals(req.getMethod()) && !"HEAD".equals(req.getMethod())
                && !"OPTIONS".equals(req.getMethod());
        if (changesSomething && req.getRequestURI().startsWith("/api/")) {
            String origin = req.getHeader("Origin");
            String host = req.getHeader("Host");
            boolean sameOrigin = origin == null || host == null
                    || origin.equals("http://" + host) || origin.equals("https://" + host);
            if (!isLocalHost(host) || !sameOrigin) {
                res.sendError(HttpServletResponse.SC_FORBIDDEN, "Changes are only allowed from the bot's own pages.");
                return;
            }
        }
        chain.doFilter(req, res);
    }

    private static boolean isLocalHost(String host) {
        if (host == null) return false;
        String h = host.replaceFirst(":\\d+$", "");
        return h.equals("localhost") || h.equals("127.0.0.1") || h.equals("[::1]");
    }
}
