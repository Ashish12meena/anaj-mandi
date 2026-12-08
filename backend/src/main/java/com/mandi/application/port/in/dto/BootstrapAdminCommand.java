package com.mandi.application.port.in.dto;

/** @param mobile the configured mobile number, as typed (normalised by the use case); blank = off */
public record BootstrapAdminCommand(String mobile) {
}
