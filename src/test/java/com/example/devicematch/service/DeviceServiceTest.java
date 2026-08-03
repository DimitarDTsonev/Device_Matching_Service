package com.example.devicematch.service;

import com.example.devicematch.domain.Device;
import com.example.devicematch.domain.MatchResult;
import com.example.devicematch.repository.DeviceRepository;
import com.example.devicematch.support.DeviceKey;
import com.example.devicematch.useragent.ParsedUserAgent;
import com.example.devicematch.useragent.UserAgentParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeviceServiceTest {

    @Mock
    private DeviceRepository repository;

    @Mock
    private UserAgentParser userAgentParser;

    @InjectMocks
    private DeviceService service;

    @Test
    void matchParsesUserAgentAndDelegatesWithDeterministicKey() {
        String ua = "some-user-agent";
        ParsedUserAgent parsed = new ParsedUserAgent("Windows NT", "10.0", "Chrome", "120");
        when(userAgentParser.parse(ua)).thenReturn(parsed);

        String expectedId = DeviceKey.from("Windows NT", "10.0", "Chrome", "120");
        Device stored = new Device(expectedId, 1L, "Windows NT", "10.0", "Chrome", "120");
        when(repository.matchOrCreate(eq(expectedId), any(), any(), any(), any()))
                .thenReturn(new MatchResult(stored, true));

        MatchResult result = service.match(ua);

        assertThat(result.created()).isTrue();
        assertThat(result.device().deviceId()).isEqualTo(expectedId);
        verify(repository).matchOrCreate(expectedId, "Windows NT", "10.0", "Chrome", "120");
    }

    @Test
    void getByIdReturnsDeviceWhenPresent() {
        Device device = new Device("id-1", 3L, "Mac OS", "14", "Safari", "17");
        when(repository.findById("id-1")).thenReturn(Optional.of(device));

        assertThat(service.getById("id-1")).isEqualTo(device);
    }

    @Test
    void getByIdThrowsWhenMissing() {
        when(repository.findById("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById("missing"))
                .isInstanceOf(DeviceNotFoundException.class);
    }

    @Test
    void getByOsNameDelegatesToRepository() {
        Device device = new Device("id-2", 1L, "Windows NT", "10.0", "Edge", "120");
        when(repository.findByOsName("Windows NT")).thenReturn(List.of(device));

        assertThat(service.getByOsName("Windows NT")).containsExactly(device);
    }

    @Test
    void deleteByIdDelegatesToRepository() {
        when(repository.deleteById("id-1")).thenReturn(true);

        assertThat(service.deleteById("id-1")).isTrue();
        verify(repository).deleteById("id-1");
    }

    @Test
    void deleteByIdsDelegatesToRepository() {
        List<String> ids = List.of("id-1", "id-2");
        when(repository.deleteByIds(ids)).thenReturn(2);

        assertThat(service.deleteByIds(ids)).isEqualTo(2);
        verify(repository).deleteByIds(ids);
    }
}