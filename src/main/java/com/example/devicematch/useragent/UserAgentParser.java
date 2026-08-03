package com.example.devicematch.useragent;

/**
 * Extracts device-distinguishing fields from a raw User-Agent string.
 *
 * <p>Kept as an interface so the parsing implementation (Yauaa here) can be swapped
 * or mocked in unit tests without touching the service layer.
 */
public interface UserAgentParser {

    ParsedUserAgent parse(String userAgent);
}