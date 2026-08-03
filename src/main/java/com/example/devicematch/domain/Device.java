package com.example.devicematch.domain;

/**
 * A stored device profile.
 *
 * @param deviceId       deterministic unique identifier (see {@code DeviceKey})
 * @param hitCount       number of times this device has been seen
 * @param osName         operating system name (e.g. "Windows NT", "Mac OS")
 * @param osVersion      operating system version
 * @param browserName    browser name (e.g. "Chrome", "Firefox")
 * @param browserVersion browser version
 */
public record Device(
        String deviceId,
        long hitCount,
        String osName,
        String osVersion,
        String browserName,
        String browserVersion) {
}