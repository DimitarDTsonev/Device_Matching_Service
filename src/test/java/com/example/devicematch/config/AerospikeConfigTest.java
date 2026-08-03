package com.example.devicematch.config;

import com.aerospike.client.Host;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AerospikeConfigTest {

    @Test
    void parsesSingleHostWithExplicitPort() {
        Host[] hosts = AerospikeConfig.parseHosts("localhost:3000");

        assertThat(hosts).hasSize(1);
        assertThat(hosts[0].name).isEqualTo("localhost");
        assertThat(hosts[0].port).isEqualTo(3000);
    }

    @Test
    void parsesMultipleCommaSeparatedHostsAndTrimsWhitespace() {
        Host[] hosts = AerospikeConfig.parseHosts(" node1:3000 , node2:3001 ");

        assertThat(hosts).hasSize(2);
        assertThat(hosts[0].name).isEqualTo("node1");
        assertThat(hosts[0].port).isEqualTo(3000);
        assertThat(hosts[1].name).isEqualTo("node2");
        assertThat(hosts[1].port).isEqualTo(3001);
    }

    @Test
    void defaultsPortTo3000WhenOmitted() {
        Host[] hosts = AerospikeConfig.parseHosts("db-server");

        assertThat(hosts).hasSize(1);
        assertThat(hosts[0].name).isEqualTo("db-server");
        assertThat(hosts[0].port).isEqualTo(3000);
    }

    @Test
    void ignoresEmptyEntriesFromStrayCommas() {
        Host[] hosts = AerospikeConfig.parseHosts("node1:3000,");

        assertThat(hosts).hasSize(1);
        assertThat(hosts[0].name).isEqualTo("node1");
    }
}