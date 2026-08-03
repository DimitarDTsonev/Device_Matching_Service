package com.example.devicematch.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AerospikePropertiesTest {

    @Test
    void hasSensibleDefaults() {
        AerospikeProperties properties = new AerospikeProperties();

        assertThat(properties.getHosts()).isEqualTo("localhost:3000");
        assertThat(properties.getNamespace()).isEqualTo("test");
        assertThat(properties.getSet()).isEqualTo("devices");
        assertThat(properties.getOsNameIndex()).isEqualTo("idx_devices_os_name");
    }

    @Test
    void settersOverrideDefaults() {
        AerospikeProperties properties = new AerospikeProperties();

        properties.setHosts("node1:3000,node2:3000");
        properties.setNamespace("prod");
        properties.setSet("devices_v2");
        properties.setOsNameIndex("custom_os_index");

        assertThat(properties.getHosts()).isEqualTo("node1:3000,node2:3000");
        assertThat(properties.getNamespace()).isEqualTo("prod");
        assertThat(properties.getSet()).isEqualTo("devices_v2");
        assertThat(properties.getOsNameIndex()).isEqualTo("custom_os_index");
    }
}