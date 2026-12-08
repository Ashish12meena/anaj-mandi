package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.AdminMandiResult;
import com.mandi.application.port.in.dto.SaveMandiCommand;

/** Changes a supported mandi's name, Hindi name, district or state. */
public interface UpdateMandiUseCase {
    AdminMandiResult update(SaveMandiCommand command);
}
