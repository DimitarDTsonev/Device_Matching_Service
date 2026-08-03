package com.example.devicematch.repository;

import com.example.devicematch.domain.Device;
import com.example.devicematch.domain.MatchResult;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DeviceRepository {

    /**
     * Matches an existing device by its deterministic id (incrementing its hit count) or
     * creates a new profile with a hit count of 1.
     */
    MatchResult matchOrCreate(String deviceId, String osName, String osVersion,
                              String browserName, String browserVersion);

    Optional<Device> findById(String deviceId);

    List<Device> findByOsName(String osName);

    /** @return {@code true} if a record existed and was deleted. */
    boolean deleteById(String deviceId);

    /** @return the number of records that actually existed and were deleted. */
    int deleteByIds(Collection<String> deviceIds);
}