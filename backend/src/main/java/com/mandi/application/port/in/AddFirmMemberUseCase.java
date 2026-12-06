package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.AddFirmMemberCommand;
import com.mandi.application.port.in.dto.FirmMemberResult;

/** Adds a person by name and mobile number (PRD 4.1 "Adding staff"). Owner only. */
public interface AddFirmMemberUseCase {

    FirmMemberResult add(AddFirmMemberCommand command);
}
