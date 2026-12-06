package com.mandi.infrastructure.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.mandi.application.port.out.SmsPort;
import com.mandi.domain.policy.MobileNumber;

/**
 * DEVELOPMENT ONLY ({@code app.sms.provider=log}, Tech Stack 8): nothing is sent; the OTP is
 * written to the local log so a developer can type it in. Never enable on a server: the PRD
 * forbids OTPs in logs. With any other provider value this bean does not exist, and the app
 * will not start until a real SMS client is configured.
 */
@Component
@ConditionalOnProperty(prefix = "app.sms", name = "provider", havingValue = "log")
class LogSmsClient implements SmsPort {

    private static final Logger log = LoggerFactory.getLogger(LogSmsClient.class);

    LogSmsClient() {
        log.warn("SMS provider is 'log': OTPs are written to this log and not sent. Development only.");
    }

    @Override
    public void sendOtp(String mobile, String code) {
        log.warn("DEV SMS (not sent) to={} otp={}", MobileNumber.masked(mobile), code);
    }
}
