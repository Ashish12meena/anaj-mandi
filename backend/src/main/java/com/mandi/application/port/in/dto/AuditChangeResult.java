package com.mandi.application.port.in.dto;

/**
 * One value of an audit log entry: its name as stored (e.g. {@code netPayable}, {@code crop}), and the
 * old and new value as text. Null = no value (nothing before a record was made, nothing after a delete).
 */
public record AuditChangeResult(String field, String before, String after) {
}
