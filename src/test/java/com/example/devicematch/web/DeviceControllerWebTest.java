package com.example.devicematch.web;

import com.aerospike.client.AerospikeException;
import com.example.devicematch.domain.Device;
import com.example.devicematch.domain.MatchResult;
import com.example.devicematch.service.DeviceNotFoundException;
import com.example.devicematch.service.DeviceService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DeviceController.class)
class DeviceControllerWebTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DeviceService deviceService;

    @Test
    void matchReturns201AndLocationWhenDeviceCreated() throws Exception {
        Device device = new Device("abc123", 1L, "Windows NT", "10.0", "Chrome", "120");
        when(deviceService.match(anyString())).thenReturn(new MatchResult(device, true));

        mockMvc.perform(post("/api/v1/devices/match")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userAgent\":\"Mozilla/5.0 ... Chrome/120\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/devices/abc123"))
                .andExpect(jsonPath("$.deviceId").value("abc123"))
                .andExpect(jsonPath("$.hitCount").value(1))
                .andExpect(jsonPath("$.browserName").value("Chrome"))
                .andExpect(content().string(containsString("\n")));
    }

    @Test
    void matchReturns200WhenDeviceMatched() throws Exception {
        Device device = new Device("abc123", 2L, "Windows NT", "10.0", "Chrome", "120");
        when(deviceService.match(anyString())).thenReturn(new MatchResult(device, false));

        mockMvc.perform(post("/api/v1/devices/match")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userAgent\":\"Mozilla/5.0 ... Chrome/120\"}"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("Location"))
                .andExpect(jsonPath("$.hitCount").value(2));
    }

    @Test
    void matchAcceptsUserAgentHeader() throws Exception {
        String userAgent = "Mozilla/5.0 Firefox/121";
        Device device = new Device("firefox", 1L, "Linux", "6", "Firefox", "121");
        when(deviceService.match(userAgent)).thenReturn(new MatchResult(device, true));

        mockMvc.perform(post("/api/v1/devices/match").header("User-Agent", userAgent))
                .andExpect(status().isCreated());

        verify(deviceService).match(userAgent);
    }

    @Test
    void matchReturns400WhenNoUserAgentProvided() throws Exception {
        mockMvc.perform(post("/api/v1/devices/match")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void matchReturns400ForOversizedUserAgent() throws Exception {
        String oversized = "a".repeat(2049);

        mockMvc.perform(post("/api/v1/devices/match")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userAgent\":\"" + oversized + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "The User-Agent must not exceed 2048 characters."));
    }

    @Test
    void malformedJsonReturnsControlled400Response() throws Exception {
        mockMvc.perform(post("/api/v1/devices/match")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "The request body contains invalid JSON."));
    }

    @Test
    void getByIdReturns404WhenMissing() throws Exception {
        when(deviceService.getById("missing")).thenThrow(new DeviceNotFoundException("missing"));

        mockMvc.perform(get("/api/v1/devices/missing"))
                .andExpect(status().isNotFound());
    }

    @Test
    void databaseErrorReturnsGeneric503WithoutLeakingDetails() throws Exception {
        when(deviceService.match(anyString()))
                .thenThrow(new AerospikeException("secret database details"));

        mockMvc.perform(post("/api/v1/devices/match")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userAgent\":\"Mozilla/5.0 ... Chrome/120\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value(
                        "The device database is temporarily unavailable."));
    }

    @Test
    void getByOsNameReturnsList() throws Exception {
        Device device = new Device("abc123", 5L, "Windows NT", "10.0", "Edge", "120");
        when(deviceService.getByOsName("Windows NT")).thenReturn(List.of(device));

        mockMvc.perform(get("/api/v1/devices").param("osName", " Windows NT "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].deviceId").value("abc123"))
                .andExpect(jsonPath("$[0].osName").value("Windows NT"));

        verify(deviceService).getByOsName("Windows NT");
    }

    @Test
    void getByOsNameRejectsBlankValue() throws Exception {
        mockMvc.perform(get("/api/v1/devices").param("osName", "   "))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deleteByIdReturns204() throws Exception {
        when(deviceService.deleteById("abc123")).thenReturn(true);

        mockMvc.perform(delete("/api/v1/devices/abc123"))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleteByIdsAcceptsCommaSeparatedIdsAndReturnsSummary() throws Exception {
        when(deviceService.deleteByIds(List.of("a", "b"))).thenReturn(2);

        mockMvc.perform(delete("/api/v1/devices").param("ids", "a,b"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requested").value(2))
                .andExpect(jsonPath("$.deleted").value(2));
    }

    @Test
    void deleteByIdsTrimsAndDeduplicatesValues() throws Exception {
        when(deviceService.deleteByIds(List.of("a", "b"))).thenReturn(1);

        mockMvc.perform(delete("/api/v1/devices").param("ids", " a ", "b", "a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requested").value(2))
                .andExpect(jsonPath("$.deleted").value(1));

        verify(deviceService).deleteByIds(List.of("a", "b"));
    }
}