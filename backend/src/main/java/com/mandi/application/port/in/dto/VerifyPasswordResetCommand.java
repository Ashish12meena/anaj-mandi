package com.mandi.application.port.in.dto;

public record VerifyPasswordResetCommand(String mobile, String code) {
}
