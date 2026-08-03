package com.example.devicematch.repository;

import com.aerospike.client.AerospikeClient;
import com.aerospike.client.AerospikeException;
import com.aerospike.client.ResultCode;
import com.aerospike.client.query.IndexType;
import com.example.devicematch.config.AerospikeProperties;
import com.example.devicematch.domain.Device;
import com.example.devicematch.domain.MatchResult;
import com.example.devicematch.support.DeviceKey;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Optional integration tests for {@link AerospikeDeviceRepository} against a real local
 * Aerospike. Each test owns its data and can run independently.
 */
class AerospikeDeviceRepositoryLiveTest {

    private static AerospikeClient client;
    private static AerospikeProperties properties;
    private static AerospikeDeviceRepository repository;

    @BeforeAll
    static void setUp() {
        String host = System.getenv().getOrDefault("AEROSPIKE_HOST", "localhost");
        int port = Integer.parseInt(System.getenv().getOrDefault("AEROSPIKE_PORT", "3000"));

        try {
            client = new AerospikeClient(host, port);
        } catch (RuntimeException e) {
            assumeTrue(false, "Aerospike not reachable on " + host + ":" + port
                    + " — skipping. Run 'docker compose up -d' to enable this test.");
        }

        properties = new AerospikeProperties();
        properties.setSet("devices_it");
        properties.setOsNameIndex("idx_devices_it_os");
        ensureIndex();
        repository = new AerospikeDeviceRepository(client, properties);
    }

    @BeforeEach
    void resetData() {
        truncateTestSet();
    }

    @AfterAll
    static void tearDown() {
        if (client != null) {
            truncateTestSet();
            client.close();
        }
    }

    private static void ensureIndex() {
        try {
            client.createIndex(null, properties.getNamespace(), properties.getSet(),
                    properties.getOsNameIndex(), AerospikeDeviceRepository.BIN_OS_NAME,
                    IndexType.STRING).waitTillComplete();
        } catch (AerospikeException e) {
            if (e.getResultCode() != ResultCode.INDEX_ALREADY_EXISTS) {
                throw e;
            }
        }
    }

    private static void truncateTestSet() {
        try {
            client.truncate(null, properties.getNamespace(), properties.getSet(), null);
        } catch (RuntimeException ignored) {
            // The set may not exist before the first test writes a record.
        }
    }

    private static String id(String os, String osV, String browser, String browserV) {
        return DeviceKey.from(os, osV, browser, browserV);
    }

    @Test
    void createsANewDeviceThenIncrementsOnRepeat() {
        String deviceId = id("Windows NT", "10.0", "Chrome", "120");

        MatchResult first = repository.matchOrCreate(
                deviceId, "Windows NT", "10.0", "Chrome", "120");
        MatchResult second = repository.matchOrCreate(
                deviceId, "Windows NT", "10.0", "Chrome", "120");

        assertThat(first.created()).isTrue();
        assertThat(first.device().hitCount()).isEqualTo(1);
        assertThat(second.created()).isFalse();
        assertThat(second.device().hitCount()).isEqualTo(2);
    }

    @Test
    void concurrentMatchesCreateOneProfileWithoutLostHits() throws Exception {
        int requests = 24;
        String deviceId = id("Linux", "6", "Firefox", "121");
        ExecutorService executor = Executors.newFixedThreadPool(8);

        try {
            List<Callable<MatchResult>> calls = new ArrayList<>();
            for (int i = 0; i < requests; i++) {
                calls.add(() -> repository.matchOrCreate(
                        deviceId, "Linux", "6", "Firefox", "121"));
            }

            List<Future<MatchResult>> futures = executor.invokeAll(calls);
            List<MatchResult> results = new ArrayList<>();
            for (Future<MatchResult> future : futures) {
                results.add(future.get());
            }

            assertThat(results).filteredOn(MatchResult::created).hasSize(1);
            assertThat(repository.findById(deviceId))
                    .hasValueSatisfying(device ->
                            assertThat(device.hitCount()).isEqualTo((long) requests));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void findsAStoredDeviceAndReturnsEmptyForUnknownId() {
        String deviceId = id("Windows NT", "10.0", "Chrome", "120");
        repository.matchOrCreate(deviceId, "Windows NT", "10.0", "Chrome", "120");

        assertThat(repository.findById(deviceId)).isPresent();
        assertThat(repository.findById("no-such-device")).isEmpty();
    }

    @Test
    void listsOnlyDevicesWithTheRequestedOsName() {
        repository.matchOrCreate(id("Windows NT", "10.0", "Edge", "120"),
                "Windows NT", "10.0", "Edge", "120");
        repository.matchOrCreate(id("Mac OS", "14", "Safari", "17"),
                "Mac OS", "14", "Safari", "17");

        List<Device> windowsDevices = repository.findByOsName("Windows NT");

        assertThat(windowsDevices).hasSize(1);
        assertThat(windowsDevices).extracting(Device::osName).containsOnly("Windows NT");
        assertThat(repository.findByOsName("Plan 9")).isEmpty();
    }

    @Test
    void deletesSingleDeviceIdempotently() {
        String deviceId = id("Windows NT", "10.0", "Chrome", "120");
        repository.matchOrCreate(deviceId, "Windows NT", "10.0", "Chrome", "120");

        assertThat(repository.deleteById(deviceId)).isTrue();
        assertThat(repository.deleteById(deviceId)).isFalse();
        assertThat(repository.findById(deviceId)).isEmpty();
    }

    @Test
    void batchDeletesMultipleDevicesAndCountsOnlyExistingUniqueIds() {
        String linux = id("Linux", "6", "Firefox", "121");
        String android = id("Android", "14", "Chrome", "120");
        repository.matchOrCreate(linux, "Linux", "6", "Firefox", "121");
        repository.matchOrCreate(android, "Android", "14", "Chrome", "120");

        int deleted = repository.deleteByIds(List.of(linux, android, linux, "missing-id"));

        assertThat(deleted).isEqualTo(2);
        assertThat(repository.findById(linux)).isEmpty();
        assertThat(repository.findById(android)).isEmpty();
    }
}