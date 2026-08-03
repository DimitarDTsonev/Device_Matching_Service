package com.example.devicematch.web.dto;

import com.example.devicematch.domain.Device;

public record DeviceResponse(
        String deviceId,
        long hitCount,
        String osName,
        String osVersion,
        String browserName,
        String browserVersion) {

    public static DeviceResponse from(Device device) {
        return new DeviceResponse(
                device.deviceId(),
                device.hitCount(),
                device.osName(),
                device.osVersion(),
                device.browserName(),
                device.browserVersion());
    }
}