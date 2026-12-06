package com.mandi.application.port.in.dto;

import java.util.List;

/** By name, active and deactivated together (the screen filters). */
public record PartyListResult(List<PartyResult> parties) {
}
