package com.example.devicematch.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Externalised Aerospike settings, bound from the {@code aerospike.*} properties.
 */
@ConfigurationProperties(prefix = "aerospike")
public class AerospikeProperties {

    /** Comma-separated list of seed hosts, each as {@code host:port}. */
    private String hosts = "localhost:3000";

    /** Aerospike namespace (the community Docker image ships a {@code test} namespace). */
    private String namespace = "test";

    /** Set (table) that holds device records. */
    private String set = "devices";

    /** Name of the secondary index created on the {@code osName} bin. */
    private String osNameIndex = "idx_devices_os_name";

    public String getHosts() {
        return hosts;
    }

    public void setHosts(String hosts) {
        this.hosts = hosts;
    }

    public String getNamespace() {
        return namespace;
    }

    public void setNamespace(String namespace) {
        this.namespace = namespace;
    }

    public String getSet() {
        return set;
    }

    public void setSet(String set) {
        this.set = set;
    }

    public String getOsNameIndex() {
        return osNameIndex;
    }

    public void setOsNameIndex(String osNameIndex) {
        this.osNameIndex = osNameIndex;
    }
}