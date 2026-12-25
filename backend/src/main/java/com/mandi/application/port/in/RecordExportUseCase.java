package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.RecordExportCommand;

/** Notes in the audit log who took out which figures. */
public interface RecordExportUseCase {

    void record(RecordExportCommand command);
}
