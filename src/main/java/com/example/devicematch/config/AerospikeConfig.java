package com.example.devicematch.config;

import com.aerospike.client.AerospikeClient;
import com.aerospike.client.AerospikeException;
import com.aerospike.client.Host;
import com.aerospike.client.ResultCode;
import com.aerospike.client.policy.ClientPolicy;
import com.aerospike.client.query.IndexType;
import com.aerospike.client.task.IndexTask;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Arrays;

import static com.example.devicematch.repository.AerospikeDeviceRepository.BIN_OS_NAME;

@Configuration
@EnableConfigurationProperties(AerospikeProperties.class)
public class AerospikeConfig {

    private static final Logger log = LoggerFactory.getLogger(AerospikeConfig.class);

    private final AerospikeProperties properties;

    public AerospikeConfig(AerospikeProperties properties) {
        this.properties = properties;
    }

    /**
     * Single shared, thread-safe client. {@code destroyMethod = "close"} lets Spring
     * release the underlying connections cleanly on shutdown.
     */
    @Bean(destroyMethod = "close")
    public AerospikeClient aerospikeClient() {
        Host[] hosts = parseHosts(properties.getHosts());
        AerospikeClient client = new AerospikeClient(new ClientPolicy(), hosts);
        ensureOsNameIndex(client);
        return client;
    }

    /**
     * Creates the secondary index that powers "get all devices for a given OS name".
     * Only the expected "already exists" result is ignored; configuration, connection,
     * permission, and other server failures abort startup instead of being hidden.
     */
    private void ensureOsNameIndex(AerospikeClient client) {
        try {
            IndexTask task = client.createIndex(null,
                    properties.getNamespace(),
                    properties.getSet(),
                    properties.getOsNameIndex(),
                    BIN_OS_NAME,
                    IndexType.STRING);
            task.waitTillComplete();
            log.info("Secondary index '{}' created on bin '{}'", properties.getOsNameIndex(), BIN_OS_NAME);
        } catch (AerospikeException e) {
            if (e.getResultCode() != ResultCode.INDEX_ALREADY_EXISTS) {
                throw e;
            }
            log.info("Secondary index '{}' already exists", properties.getOsNameIndex());
        }
    }

    static Host[] parseHosts(String hosts) {
        return Arrays.stream(hosts.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(AerospikeConfig::toHost)
                .toArray(Host[]::new);
    }

    private static Host toHost(String hostPort) {
        String[] parts = hostPort.split(":");
        String name = parts[0].trim();
        int port = parts.length > 1 ? Integer.parseInt(parts[1].trim()) : 3000;
        return new Host(name, port);
    }
}