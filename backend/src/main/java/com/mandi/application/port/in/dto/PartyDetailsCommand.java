package com.mandi.application.port.in.dto;

/**
 * A farmer's or client's details as typed (PRD 7.1). Only the name is required; the mobile number
 * is an Indian mobile in any common format, stored as +91XXXXXXXXXX. Blank fields are stored empty.
 */
public record PartyDetailsCommand(String name, String mobile, String email, String villageCity, String address,
                                  String district, String state, String notes) {
}
