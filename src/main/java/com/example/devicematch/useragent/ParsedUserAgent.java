package com.example.devicematch.useragent;

/**
 * The four device-distinguishing fields extracted from a User-Agent string.
 */
public record ParsedUserAgent(
        String osName,
        String osVersion,
        String browserName,
        String browserVersion) {
}