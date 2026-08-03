package com.example.devicematch.web.dto;

/**
 * Body for the match endpoint. The User-Agent may instead be supplied via the
 * standard {@code User-Agent} request header, so this field is not mandatory on its own.
 */
public record MatchDeviceRequest(String userAgent) {
}