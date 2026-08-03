package com.example.devicematch.support;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DeviceKeyTest {

    @Test
    void sameCharacteristicsProduceSameKey() {
        String a = DeviceKey.from("Windows NT", "10.0", "Chrome", "120");
        String b = DeviceKey.from("Windows NT", "10.0", "Chrome", "120");
        assertThat(a).isEqualTo(b);
    }

    @Test
    void keyIsCaseAndWhitespaceInsensitive() {
        String canonical = DeviceKey.from("Windows NT", "10.0", "Chrome", "120");
        String noisy = DeviceKey.from("  windows   nt ", "10.0", "CHROME", " 120 ");
        assertThat(noisy).isEqualTo(canonical);
    }

    @Test
    void differentCharacteristicsProduceDifferentKeys() {
        String chromeOnWindows = DeviceKey.from("Windows NT", "10.0", "Chrome", "120");
        String safariOnMac = DeviceKey.from("Mac OS", "14", "Safari", "17");
        assertThat(chromeOnWindows).isNotEqualTo(safariOnMac);
    }

    @Test
    void keyIsA64CharacterHexString() {
        String key = DeviceKey.from("Windows NT", "10.0", "Chrome", "120");
        assertThat(key).hasSize(64).matches("[0-9a-f]{64}");
    }

    @Test
    void nullFieldsAreHandledSafely() {
        assertThat(DeviceKey.from(null, null, null, null)).isNotNull();
    }
}