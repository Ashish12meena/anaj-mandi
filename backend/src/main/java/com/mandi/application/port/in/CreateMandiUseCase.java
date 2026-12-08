package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.AdminMandiResult;
import com.mandi.application.port.in.dto.SaveMandiCommand;

/**
 * Adds a supported mandi (PRD 4.8): English name, district and state required; the three
 * together are unique. Active at once, with no standard settings yet ("not set up").
 */
public interface CreateMandiUseCase {
    AdminMandiResult create(SaveMandiCommand command);
}
