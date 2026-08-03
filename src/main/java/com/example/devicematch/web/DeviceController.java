package com.example.devicematch.web;

import com.example.devicematch.domain.MatchResult;
import com.example.devicematch.service.DeviceService;
import com.example.devicematch.web.dto.DeviceResponse;
import com.example.devicematch.web.dto.MatchDeviceRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/v1/devices")
public class DeviceController {

    private static final int MAX_USER_AGENT_LENGTH = 2048;

    private final DeviceService deviceService;

    public DeviceController(DeviceService deviceService) {
        this.deviceService = deviceService;
    }

    /**
     * Match or create a device from a User-Agent string. The User-Agent may be provided
     * either in the JSON body ({@code {"userAgent": "..."}}) or via the {@code User-Agent}
     * header. Returns 201 when a new profile is created, 200 when an existing one matched.
     */
    @PostMapping("/match")
    public ResponseEntity<DeviceResponse> match(
            @RequestBody(required = false) MatchDeviceRequest body,
            @RequestHeader(value = "User-Agent", required = false) String headerUserAgent) {

        String userAgent = resolveUserAgent(body, headerUserAgent);
        MatchResult result = deviceService.match(userAgent);
        DeviceResponse response = DeviceResponse.from(result.device());

        if (result.created()) {
            URI location = URI.create("/api/v1/devices/" + response.deviceId());
            return ResponseEntity.created(location).body(response);
        }
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    @GetMapping("/{id}")
    public DeviceResponse getById(@PathVariable String id) {
        return DeviceResponse.from(deviceService.getById(id));
    }

    @GetMapping
    public List<DeviceResponse> getByOsName(@RequestParam("osName") String osName) {
        String normalizedOsName = requireNonBlank(osName, "osName");
        return deviceService.getByOsName(normalizedOsName).stream()
                .map(DeviceResponse::from)
                .toList();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteById(@PathVariable String id) {
        deviceService.deleteById(requireNonBlank(id, "id"));
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    public DeleteSummary deleteByIds(@RequestParam("ids") List<String> ids) {
        List<String> normalizedIds = ids.stream()
                .map(String::trim)
                .filter(id -> !id.isEmpty())
                .distinct()
                .toList();
        if (normalizedIds.isEmpty()) {
            throw new BadRequestException("At least one non-blank device id must be provided.");
        }

        int deleted = deviceService.deleteByIds(normalizedIds);
        return new DeleteSummary(normalizedIds.size(), deleted);
    }

    private static String resolveUserAgent(MatchDeviceRequest body, String headerUserAgent) {
        String userAgent = null;
        if (body != null && body.userAgent() != null && !body.userAgent().isBlank()) {
            userAgent = body.userAgent().trim();
        } else if (headerUserAgent != null && !headerUserAgent.isBlank()) {
            userAgent = headerUserAgent.trim();
        }

        if (userAgent == null) {
            throw new BadRequestException(
                    "A User-Agent must be provided in the request body ('userAgent') "
                            + "or the 'User-Agent' header.");
        }
        if (userAgent.length() > MAX_USER_AGENT_LENGTH) {
            throw new BadRequestException(
                    "The User-Agent must not exceed " + MAX_USER_AGENT_LENGTH + " characters.");
        }
        return userAgent;
    }

    private static String requireNonBlank(String value, String parameterName) {
        if (value == null || value.isBlank()) {
            throw new BadRequestException("The '" + parameterName + "' parameter must not be blank.");
        }
        return value.trim();
    }

    public record DeleteSummary(int requested, int deleted) {
    }
}