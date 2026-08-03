package com.example.devicematch.repository;

import com.aerospike.client.AerospikeException;
import com.aerospike.client.BatchRecord;
import com.aerospike.client.BatchResults;
import com.aerospike.client.Bin;
import com.aerospike.client.IAerospikeClient;
import com.aerospike.client.Key;
import com.aerospike.client.Operation;
import com.aerospike.client.Record;
import com.aerospike.client.ResultCode;
import com.aerospike.client.policy.RecordExistsAction;
import com.aerospike.client.policy.WritePolicy;
import com.aerospike.client.query.Filter;
import com.aerospike.client.query.RecordSet;
import com.aerospike.client.query.Statement;
import com.example.devicematch.config.AerospikeProperties;
import com.example.devicematch.domain.Device;
import com.example.devicematch.domain.MatchResult;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

/**
 * Aerospike-backed implementation using the raw Java client.
 *
 * <p>Matching uses a deterministic key and bounded retries. Existing records are updated
 * with {@link RecordExistsAction#UPDATE_ONLY}; missing records are created with
 * {@link RecordExistsAction#CREATE_ONLY}. This prevents a concurrent delete from turning
 * an increment into a partial upsert and handles concurrent creators without duplicates.
 */
@Repository
public class AerospikeDeviceRepository implements DeviceRepository {

    public static final String BIN_DEVICE_ID = "deviceId";
    public static final String BIN_HIT_COUNT = "hitCount";
    public static final String BIN_OS_NAME = "osName";
    public static final String BIN_OS_VERSION = "osVersion";
    public static final String BIN_BROWSER_NAME = "browserName";
    public static final String BIN_BROWSER_VERSION = "browserVersion";

    private static final int MAX_MATCH_ATTEMPTS = 5;

    private final IAerospikeClient client;
    private final AerospikeProperties properties;

    public AerospikeDeviceRepository(IAerospikeClient client, AerospikeProperties properties) {
        this.client = client;
        this.properties = properties;
    }

    @Override
    public MatchResult matchOrCreate(String deviceId, String osName, String osVersion,
                                     String browserName, String browserVersion) {
        Key key = key(deviceId);
        AerospikeException lastRace = null;

        for (int attempt = 0; attempt < MAX_MATCH_ATTEMPTS; attempt++) {
            try {
                return new MatchResult(incrementExisting(key), false);
            } catch (AerospikeException e) {
                if (e.getResultCode() != ResultCode.KEY_NOT_FOUND_ERROR) {
                    throw e;
                }
                lastRace = e;
            }

            try {
                create(key, deviceId, osName, osVersion, browserName, browserVersion);
                Device created = new Device(
                        deviceId, 1L, osName, osVersion, browserName, browserVersion);
                return new MatchResult(created, true);
            } catch (AerospikeException e) {
                if (e.getResultCode() != ResultCode.KEY_EXISTS_ERROR) {
                    throw e;
                }
                // Another request created the profile first. Retry the UPDATE_ONLY path.
                lastRace = e;
            }
        }

        if (lastRace != null) {
            throw lastRace;
        }
        throw new IllegalStateException("Device matching retry loop ended unexpectedly.");
    }

    private Device incrementExisting(Key key) {
        WritePolicy updatePolicy = new WritePolicy();
        updatePolicy.recordExistsAction = RecordExistsAction.UPDATE_ONLY;

        Record record = client.operate(updatePolicy, key,
                Operation.add(new Bin(BIN_HIT_COUNT, 1L)),
                Operation.get());
        return toDevice(record);
    }

    private void create(Key key, String deviceId, String osName, String osVersion,
                        String browserName, String browserVersion) {
        WritePolicy createPolicy = new WritePolicy();
        createPolicy.recordExistsAction = RecordExistsAction.CREATE_ONLY;

        client.put(createPolicy, key,
                new Bin(BIN_DEVICE_ID, deviceId),
                new Bin(BIN_HIT_COUNT, 1L),
                new Bin(BIN_OS_NAME, osName),
                new Bin(BIN_OS_VERSION, osVersion),
                new Bin(BIN_BROWSER_NAME, browserName),
                new Bin(BIN_BROWSER_VERSION, browserVersion));
    }

    @Override
    public Optional<Device> findById(String deviceId) {
        Record record = client.get(null, key(deviceId));
        return Optional.ofNullable(record).map(this::toDevice);
    }

    @Override
    public List<Device> findByOsName(String osName) {
        Statement statement = new Statement();
        statement.setNamespace(properties.getNamespace());
        statement.setSetName(properties.getSet());
        statement.setFilter(Filter.equal(BIN_OS_NAME, osName));

        List<Device> devices = new ArrayList<>();
        try (RecordSet recordSet = client.query(null, statement)) {
            while (recordSet.next()) {
                devices.add(toDevice(recordSet.getRecord()));
            }
        }
        return devices;
    }

    @Override
    public boolean deleteById(String deviceId) {
        return client.delete(null, key(deviceId));
    }

    @Override
    public int deleteByIds(Collection<String> deviceIds) {
        Key[] keys = new LinkedHashSet<>(deviceIds).stream()
                .map(this::key)
                .toArray(Key[]::new);
        if (keys.length == 0) {
            return 0;
        }

        BatchResults results = client.delete(null, null, keys);
        int deleted = 0;
        for (BatchRecord record : results.records) {
            if (record.resultCode == ResultCode.OK) {
                deleted++;
            } else if (record.resultCode != ResultCode.KEY_NOT_FOUND_ERROR) {
                throw new AerospikeException(record.resultCode);
            }
        }
        return deleted;
    }

    private Key key(String deviceId) {
        return new Key(properties.getNamespace(), properties.getSet(), deviceId);
    }

    private Device toDevice(Record record) {
        return new Device(
                record.getString(BIN_DEVICE_ID),
                record.getLong(BIN_HIT_COUNT),
                record.getString(BIN_OS_NAME),
                record.getString(BIN_OS_VERSION),
                record.getString(BIN_BROWSER_NAME),
                record.getString(BIN_BROWSER_VERSION));
    }
}
