package com.example.devicematch.domain;

/**
 * Outcome of a match request.
 *
 * @param device  the stored device (with its up-to-date hit count)
 * @param created {@code true} if a brand-new profile was created, {@code false} if an
 *                existing profile was matched and its hit count incremented
 */
public record MatchResult(Device device, boolean created) {
}