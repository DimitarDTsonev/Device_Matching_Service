package com.example.devicematch.useragent;

import nl.basjes.parse.useragent.UserAgent;
import nl.basjes.parse.useragent.UserAgentAnalyzer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class YauaaUserAgentParserTest {

    private static YauaaUserAgentParser parser;

    @BeforeAll
    static void setUp() {
        UserAgentAnalyzer analyzer = UserAgentAnalyzer.newBuilder()
                .withField(UserAgent.OPERATING_SYSTEM_NAME)
                .withField(UserAgent.OPERATING_SYSTEM_VERSION)
                .withField(UserAgent.AGENT_NAME)
                .withField(UserAgent.AGENT_VERSION)
                .withCache(100)
                .hideMatcherLoadStats()
                .build();
        parser = new YauaaUserAgentParser(analyzer);
    }

    @Test
    void parsesChromeOnWindows() {
        String ua = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                + "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";

        ParsedUserAgent result = parser.parse(ua);

        assertThat(result.browserName()).isEqualTo("Chrome");
        assertThat(result.osName()).containsIgnoringCase("Windows");
        assertThat(result.osVersion()).isEqualTo("10.0");
        assertThat(result.browserVersion()).isEqualTo("120.0.0.0");
    }

    @Test
    void extractsFullFirefoxVersion() {
        String ua = "Mozilla/5.0 (X11; Linux x86_64; rv:121.0) "
                + "Gecko/20100101 Firefox/121.0";

        ParsedUserAgent result = parser.parse(ua);

        assertThat(result.browserVersion()).isEqualTo("121.0");
    }

    @Test
    void convertsMacVersionUnderscoresToDotsWhenFallbackIsNeeded() {
        String ua = "Mozilla/5.0 (Macintosh; Intel Mac OS X 14_2_1) "
                + "AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.2 Safari/605.1.15";

        ParsedUserAgent result = parser.parse(ua);

        assertThat(result.browserVersion()).isEqualTo("17.2");
        assertThat(result.osVersion()).doesNotContain("_");
    }

    @Test
    void parsesFirefoxOnLinux() {
        String ua = "Mozilla/5.0 (X11; Linux x86_64; rv:121.0) Gecko/20100101 Firefox/121.0";

        ParsedUserAgent result = parser.parse(ua);

        assertThat(result.browserName()).isEqualTo("Firefox");
        assertThat(result.osName()).containsIgnoringCase("Linux");
    }

    @Test
    void cleanMapsUnknownSentinelsToUnknown() {
        // The fallback contract, tested directly and deterministically (no dependency
        // on Yauaa's own classification, which flags odd inputs as "Hacker").
        assertThat(YauaaUserAgentParser.clean("??")).isEqualTo(YauaaUserAgentParser.UNKNOWN);
        assertThat(YauaaUserAgentParser.clean("")).isEqualTo(YauaaUserAgentParser.UNKNOWN);
        assertThat(YauaaUserAgentParser.clean("   ")).isEqualTo(YauaaUserAgentParser.UNKNOWN);
        assertThat(YauaaUserAgentParser.clean(null)).isEqualTo(YauaaUserAgentParser.UNKNOWN);
        assertThat(YauaaUserAgentParser.clean("Unknown")).isEqualTo(YauaaUserAgentParser.UNKNOWN);
    }

    @Test
    void cleanPreservesRealValues() {
        assertThat(YauaaUserAgentParser.clean("Chrome")).isEqualTo("Chrome");
    }

    @Test
    void flagsSuspiciousInputAsHacker() {
        // Yauaa runs security matchers: strings that look like injection/attack attempts
        // are deliberately classified as "Hacker" rather than left unknown.
        ParsedUserAgent result = parser.parse("not-a-real-user-agent-###");

        assertThat(result.browserName()).isEqualTo("Hacker");
    }

    @Test
    void handlesNullInputWithoutThrowing() {
        ParsedUserAgent result = parser.parse(null);
        assertThat(result).isNotNull();
    }
}