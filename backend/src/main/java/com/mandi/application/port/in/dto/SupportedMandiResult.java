package com.mandi.application.port.in.dto;

import java.util.UUID;

public record SupportedMandiResult(UUID id, String nameEn, String nameHi, String district, String state,
                                   boolean appDefault) {
}
