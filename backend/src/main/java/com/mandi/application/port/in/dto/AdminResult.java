package com.mandi.application.port.in.dto;

/**
 * A platform administrator. The controller keeps {@code userId} in the session; only the name
 * and mobile go to the browser.
 */
public record AdminResult(Long userId, String name, String mobile) {
}
