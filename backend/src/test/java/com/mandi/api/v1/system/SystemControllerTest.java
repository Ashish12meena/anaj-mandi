package com.mandi.api.v1.system;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.mandi.api.v1.system.mapper.SystemApiMapper;
import com.mandi.application.port.in.GetSystemInfoUseCase;
import com.mandi.application.port.in.dto.SystemInfoResult;

/** Web layer only: envelope, request id, error rendering. The use case is mocked. */
@WebMvcTest(SystemController.class)
@Import(SystemApiMapper.class)
class SystemControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    GetSystemInfoUseCase getSystemInfo;

    @Test
    void returnsTheStandardEnvelope() throws Exception {
        given(getSystemInfo.get()).willReturn(
                new SystemInfoResult("mandi-backend", "Asia/Kolkata", LocalDate.of(2026, 11, 29), "2026-27"));

        mvc.perform(get("/api/v1/system/info"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Request-Id"))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(jsonPath("$.data.businessDate").value("2026-11-29"))
                .andExpect(jsonPath("$.data.financialYear").value("2026-27"))
                .andExpect(jsonPath("$.errors").isEmpty())
                .andExpect(jsonPath("$.meta.path").value("/api/v1/system/info"))
                .andExpect(jsonPath("$.meta.requestId").isNotEmpty());
    }

    @Test
    void echoesAValidIncomingRequestId() throws Exception {
        given(getSystemInfo.get()).willReturn(
                new SystemInfoResult("mandi-backend", "Asia/Kolkata", LocalDate.of(2026, 11, 29), "2026-27"));

        mvc.perform(get("/api/v1/system/info").header("X-Request-Id", "abc-123"))
                .andExpect(header().string("X-Request-Id", "abc-123"))
                .andExpect(jsonPath("$.meta.requestId").value("abc-123"));
    }

    @Test
    void replacesAnInvalidRequestId() throws Exception {
        given(getSystemInfo.get()).willReturn(
                new SystemInfoResult("mandi-backend", "Asia/Kolkata", LocalDate.of(2026, 11, 29), "2026-27"));

        mvc.perform(get("/api/v1/system/info").header("X-Request-Id", "bad id <script>"))
                .andExpect(header().string("X-Request-Id", org.hamcrest.Matchers.not("bad id <script>")));
    }

    @Test
    void unexpectedFailureIsAFixedMessageWithoutDetail() throws Exception {
        given(getSystemInfo.get()).willThrow(new IllegalStateException("secret database detail"));

        mvc.perform(get("/api/v1/system/info"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("Something went wrong. Please try again."))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @Test
    void unknownPathIsAnEnvelope404() throws Exception {
        mvc.perform(get("/api/v1/no-such-thing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(header().exists("X-Request-Id"));
    }
}
