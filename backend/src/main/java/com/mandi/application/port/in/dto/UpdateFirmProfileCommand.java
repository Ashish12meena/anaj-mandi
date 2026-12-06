package com.mandi.application.port.in.dto;

public record UpdateFirmProfileCommand(Long actorUserId, Long firmId, String name, String ownerName, String mobile,
                                       String email, String address, String city, String district, String state,
                                       String pincode, String businessInfo) {
}
