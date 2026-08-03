package com.example.devicematch.service;

import com.example.devicematch.domain.Device;
import com.example.devicematch.domain.MatchResult;
import com.example.devicematch.repository.DeviceRepository;
import com.example.devicematch.support.DeviceKey;
import com.example.devicematch.useragent.ParsedUserAgent;
import com.example.devicematch.useragent.UserAgentParser;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;

@Service
public class DeviceService {

    private final DeviceRepository repository;
    private final UserAgentParser userAgentParser;

    public DeviceService(DeviceRepository repository, UserAgentParser userAgentParser) {
        this.repository = repository;
        this.userAgentParser = userAgentParser;
    }

    /**
     * Parses the User-Agent, derives the deterministic device id from its
     * characteristics, then matches-or-creates the corresponding profile.
     */
    public MatchResult match(String userAgent) {
        ParsedUserAgent ua = userAgentParser.parse(userAgent);
        String deviceId = DeviceKey.from(ua.osName(), ua.osVersion(), ua.browserName(), ua.browserVersion());
        return repository.matchOrCreate(deviceId,
                ua.osName(), ua.osVersion(), ua.browserName(), ua.browserVersion());
    }

    public Device getById(String deviceId) {
        return repository.findById(deviceId)
                .orElseThrow(() -> new DeviceNotFoundException(deviceId));
    }

    public List<Device> getByOsName(String osName) {
        return repository.findByOsName(osName);
    }

    public boolean deleteById(String deviceId) {
        return repository.deleteById(deviceId);
    }

    public int deleteByIds(Collection<String> deviceIds) {
        return repository.deleteByIds(deviceIds);
    }
}