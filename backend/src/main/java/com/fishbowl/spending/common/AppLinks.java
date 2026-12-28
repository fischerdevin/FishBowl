package com.fishbowl.spending.common;

import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Addresses in the web app. They come from configuration, never from a request's Host header. */
@Component
public class AppLinks {

    private static final int MAX_LENGTH = 2000;

    private final String appUrl;

    AppLinks(@Value("${fishbowl.app-url}") String appUrl) {
        URI uri = URI.create(appUrl.strip());
        if (uri.getHost() == null || !("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))) {
            throw new IllegalArgumentException("APP_URL must be a full address, such as https://fishbowl.example.com");
        }
        this.appUrl = uri.toString().replaceAll("/+$", "");
    }

    public String to(String path) {
        return appUrl + path;
    }

    /** The path if it's a page of the web app, and otherwise the dashboard. */
    public static String localPage(String path) {
        if (path == null || path.length() > MAX_LENGTH || !path.startsWith("/") || path.startsWith("//")
                || path.startsWith("/api")) {
            return "/";
        }
        try {
            URI uri = URI.create(path);
            return uri.isAbsolute() || uri.getRawAuthority() != null ? "/" : path;
        } catch (IllegalArgumentException e) {
            return "/";
        }
    }
}
