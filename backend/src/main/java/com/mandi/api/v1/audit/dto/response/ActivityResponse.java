package com.mandi.api.v1.audit.dto.response;

import java.time.LocalDate;
import java.util.List;

public record ActivityResponse(LocalDate from, LocalDate to, List<PersonActivityResponse> people) {
}
