package com.mandi.application.port.in.dto;

import java.util.UUID;

public record UpdateGodownCommand(Long actorUserId, Long firmId, UUID godownId, String name, String address) {
}
