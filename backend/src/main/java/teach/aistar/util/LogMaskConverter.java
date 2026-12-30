package teach.aistar.util;

import ch.qos.logback.classic.pattern.ClassicConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;

/**
 * Logback 日志脱敏转换器：在日志落盘前统一掩码手机号、邮箱与密钥，
 * 避免简历正文中的个人信息被写进 run.log。
 */
public class LogMaskConverter extends ClassicConverter {

    @Override
    public String convert(ILoggingEvent event) {
        return SensitiveLogMasker.mask(event.getFormattedMessage());
    }
}
