package com.example.devicematch.config;

import nl.basjes.parse.useragent.UserAgent;
import nl.basjes.parse.useragent.UserAgentAnalyzer;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class YauaaConfigTest {

    @Test
    void buildsAnalyzerConfiguredForTheFieldsWeUse() {
        UserAgentAnalyzer analyzer = new YauaaConfig().userAgentAnalyzer();
        assertThat(analyzer).isNotNull();

        UserAgent agent = analyzer.parse(
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                        + "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36");

        // Confirms the four fields the parser relies on are actually populated.
        assertThat(agent.getValue(UserAgent.AGENT_NAME)).isEqualTo("Chrome");
        assertThat(agent.getValue(UserAgent.AGENT_VERSION)).startsWith("120");
        assertThat(agent.getValue(UserAgent.OPERATING_SYSTEM_NAME)).containsIgnoringCase("Windows");
        assertThat(agent.getValue(UserAgent.OPERATING_SYSTEM_VERSION)).isNotBlank();
    }
}