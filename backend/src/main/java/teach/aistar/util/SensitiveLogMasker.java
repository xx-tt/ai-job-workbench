package teach.aistar.util;

import java.util.regex.Pattern;

/**
 * 日志与审计文本脱敏：避免手机号、邮箱、PAT 等敏感信息落盘或被写进调用日志
 * <p>
 * 只做单向掩码，不保留原文；用于 logback 转换器与 LlmCallAuditService 的错误摘要。
 */
public final class SensitiveLogMasker {

    private static final Pattern PHONE = Pattern.compile("(?<!\\d)1[3-9]\\d{9}(?!\\d)");
    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.-]+");
    private static final Pattern PAT = Pattern.compile("\\b(pat_[A-Za-z0-9_-]{6})[A-Za-z0-9_-]+\\b");
    private static final Pattern SK = Pattern.compile("\\b(sk-[A-Za-z0-9_-]{6})[A-Za-z0-9_-]+\\b");
    private static final Pattern PASSWORD = Pattern.compile("(?i)(password|passwd|secret[_-]?key|access[_-]?key)\\s*[:=]\\s*[^\\s,;}\"]+");

    private SensitiveLogMasker() {
    }

    public static String mask(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        // 手机号统一掩码为 138****0000 形式
        String out = PHONE.matcher(text).replaceAll(match -> {
            String s = match.group();
            return s.substring(0, 3) + "****" + s.substring(7);
        });
        out = EMAIL.matcher(out).replaceAll(match -> {
            String s = match.group();
            int at = s.indexOf('@');
            return (at > 1 ? s.substring(0, 2) : s.substring(0, 1)) + "***" + s.substring(at);
        });
        out = PAT.matcher(out).replaceAll("$1***");
        out = SK.matcher(out).replaceAll("$1***");
        out = PASSWORD.matcher(out).replaceAll("$1=***");
        return out;
    }
}
