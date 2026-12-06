package com.mandi.application.port.in.dto;

/** The code sent by {@link com.mandi.application.port.in.StartFirstLoginUseCase} and the password the person chooses. */
public record CompleteFirstLoginCommand(String mobile, String code, String password) {
}
