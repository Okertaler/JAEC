package com.mailchat

import com.mailchat.ai.AppLogger
import org.junit.Test

class AppLoggerTest {

    @Test
    fun `sensitive values are redacted without losing log lines`() {
        val input = "user@example.com\n" +
            "api_key=secret\n" +
            "path=/data/user/0/private\n" +
            "subject=private subject\n" +
            "52.1234,13.4567"
        val result = AppLogger.sanitizeForLog(input)
        check(!result.contains("user@example.com"))
        check(!result.contains("secret"))
        check(!result.contains("/data/user"))
        check(!result.contains("private subject"))
        check(!result.contains("52.1234"))
        check(result.contains("\n"))
    }

    @Test
    fun `control characters are removed from a log line`() {
        val result = AppLogger.sanitizeForLog("first\rsecond\tthird")
        check(!result.contains('\r'))
        check(!result.contains('\t'))
    }
}
