package com.mandi.application.port.in.dto;

public record StartMobileChangeCommand(long userId, String newMobile, String password) {
}
