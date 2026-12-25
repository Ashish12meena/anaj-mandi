package com.mandi.application.port.in.dto;

import java.time.LocalDate;
import java.util.List;

public record ActivityResult(LocalDate from, LocalDate to, List<PersonActivityResult> people) {
}
