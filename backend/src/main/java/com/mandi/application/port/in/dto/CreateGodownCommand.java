package com.mandi.application.port.in.dto;

public record CreateGodownCommand(Long actorUserId, Long firmId, String name, String address) {
}
