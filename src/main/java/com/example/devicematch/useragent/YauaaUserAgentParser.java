package com.example.devicematch.useragent;

import nl.basjes.parse.useragent.UserAgent;
import nl.basjes.parse.useragent.UserAgentAnalyzer;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * {@link UserAgentParser} backed by Yauaa (Yet Another UserAgent Analyzer).
 *
 * <p>The {@link UserAgentAnalyzer} is expensive to build and thread-safe to reuse, so it
 * is created once as a Spring bean (see {@code YauaaConfig}) and injected here.
 */
@Component
public class YauaaUserAgentParser implements UserAgentParser {

    static final String UNKNOWN = "Unknown";

    private static final Pattern WINDOWS_VERSION =
            Pattern.compile("(?i)\\bWindows NT\\s+([0-9]+(?:\\.[0-9]+)*)");
    private static final Pattern ANDROID_VERSION =
            Pattern.compile("(?i)\\bAndroid\\s+([0-9]+(?:\\.[0-9]+)*)");
    private static final Pattern IOS_VERSION =
            Pattern.compile("(?i)\\b(?:CPU(?: iPhone)? OS|iPhone OS)\\s+([0-9_]+)");
    private static final Pattern MAC_OS_VERSION =
            Pattern.compile("(?i)\\bMac OS X\\s+([0-9_]+)");

    private static final Pattern CHROME_VERSION =
            Pattern.compile("(?i)\\b(?:Chrome|CriOS|HeadlessChrome)/([0-9]+(?:\\.[0-9]+)*)");
    private static final Pattern EDGE_VERSION =
            Pattern.compile("(?i)\\b(?:Edg|EdgA|EdgiOS)/([0-9]+(?:\\.[0-9]+)*)");
    private static final Pattern FIREFOX_VERSION =
            Pattern.compile("(?i)\\b(?:Firefox|FxiOS)/([0-9]+(?:\\.[0-9]+)*)");
    private static final Pattern SAFARI_VERSION =
            Pattern.compile("(?i)\\bVersion/([0-9]+(?:\\.[0-9]+)*)");
    private static final Pattern OPERA_VERSION =
            Pattern.compile("(?i)\\b(?:OPR|Opera)/([0-9]+(?:\\.[0-9]+)*)");

    private final UserAgentAnalyzer analyzer;

    public YauaaUserAgentParser(UserAgentAnalyzer analyzer) {
        this.analyzer = analyzer;
    }

    @Override
    public ParsedUserAgent parse(String userAgent) {
        String rawUserAgent = userAgent == null ? "" : userAgent;
        UserAgent agent = analyzer.parse(rawUserAgent);

        String osName = clean(agent.getValue(UserAgent.OPERATING_SYSTEM_NAME));
        String osVersion = clean(agent.getValue(UserAgent.OPERATING_SYSTEM_VERSION));
        String browserName = clean(agent.getValue(UserAgent.AGENT_NAME));
        String browserVersion = clean(agent.getValue(UserAgent.AGENT_VERSION));

        return new ParsedUserAgent(
                osName,
                preferFallback(osVersion, extractOsVersion(rawUserAgent)),
                browserName,
                preferMoreSpecificVersion(
                        browserVersion,
                        extractBrowserVersion(rawUserAgent, browserName)));
    }

    private static String extractOsVersion(String userAgent) {
        String version = firstMatch(userAgent, WINDOWS_VERSION);
        if (!UNKNOWN.equals(version)) {
            return version;
        }

        version = firstMatch(userAgent, ANDROID_VERSION);
        if (!UNKNOWN.equals(version)) {
            return version;
        }

        version = firstMatch(userAgent, IOS_VERSION);
        if (!UNKNOWN.equals(version)) {
            return version.replace('_', '.');
        }

        version = firstMatch(userAgent, MAC_OS_VERSION);
        if (!UNKNOWN.equals(version)) {
            return version.replace('_', '.');
        }

        return UNKNOWN;
    }

    private static String extractBrowserVersion(String userAgent, String browserName) {
        String normalizedBrowserName = browserName.toLowerCase(Locale.ROOT);

        if (normalizedBrowserName.contains("edge")) {
            return firstMatch(userAgent, EDGE_VERSION);
        }
        if (normalizedBrowserName.contains("chrome") || normalizedBrowserName.contains("chromium")) {
            return firstMatch(userAgent, CHROME_VERSION);
        }
        if (normalizedBrowserName.contains("firefox")) {
            return firstMatch(userAgent, FIREFOX_VERSION);
        }
        if (normalizedBrowserName.contains("safari")) {
            return firstMatch(userAgent, SAFARI_VERSION);
        }
        if (normalizedBrowserName.contains("opera")) {
            return firstMatch(userAgent, OPERA_VERSION);
        }

        return UNKNOWN;
    }

    private static String firstMatch(String value, Pattern pattern) {
        Matcher matcher = pattern.matcher(value);
        return matcher.find() ? clean(matcher.group(1)) : UNKNOWN;
    }

    private static String preferFallback(String parsedVersion, String fallbackVersion) {
        return UNKNOWN.equals(parsedVersion) ? fallbackVersion : parsedVersion;
    }

    private static String preferMoreSpecificVersion(String parsedVersion, String fallbackVersion) {
        if (UNKNOWN.equals(fallbackVersion)) {
            return parsedVersion;
        }
        if (UNKNOWN.equals(parsedVersion)) {
            return fallbackVersion;
        }

        int parsedParts = parsedVersion.split("\\.").length;
        int fallbackParts = fallbackVersion.split("\\.").length;
        return fallbackParts > parsedParts ? fallbackVersion : parsedVersion;
    }

    /**
     * Normalises Yauaa's sentinel values ("??", "Unknown", blanks) to a single
     * {@code "Unknown"} token so that unparseable agents still collapse consistently.
     */
    public static String clean(String value) {
        if (value == null || value.isBlank() || "??".equals(value) || UNKNOWN.equalsIgnoreCase(value)) {
            return UNKNOWN;
        }
        return value.trim();
    }
}