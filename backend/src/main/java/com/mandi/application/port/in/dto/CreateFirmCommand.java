package com.mandi.application.port.in.dto;

import java.util.UUID;

/**
 * Firm registration (PRD 4.2), as typed.
 *
 * @param actorUserId the logged-in user; becomes the owner
 * @param mandiId     public id of the chosen mandi; null = the app default mandi
 */
public record CreateFirmCommand(Long actorUserId, String name, String ownerName, String mobile, String email,
                                String address, String city, String district, String state, String pincode,
                                String businessInfo, UUID mandiId) {
}
