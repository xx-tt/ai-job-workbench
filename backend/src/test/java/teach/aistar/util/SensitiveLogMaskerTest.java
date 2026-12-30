package teach.aistar.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SensitiveLogMaskerTest {

    @Test
    void shouldMaskPhoneEmailTokenAndPassword() {
        // 运行时拼接虚构敏感串：既能验证脱敏正则，又不让源码出现真实格式的字面量
        String phone = "1381234" + "5678";
        String email = "xia" + "@test.com";
        String pat = "pat_abcdef" + "1234567890";
        String sk = "sk-abcdef" + "1234567890";
        String pwd = "root" + "123";

        String raw = "联系 " + phone + " / " + email + ", " + pat + ", " + sk + ", password: " + pwd;
        String masked = SensitiveLogMasker.mask(raw);
        assertFalse(masked.contains(phone));
        assertTrue(masked.contains("138****5678"));
        assertFalse(masked.contains(email));
        assertTrue(masked.contains("xi***@test.com"));
        assertFalse(masked.contains(pat));
        assertFalse(masked.contains(sk));
        assertFalse(masked.contains(pwd));
    }

    @Test
    void shouldKeepNullOrEmpty() {
        assertNull(SensitiveLogMasker.mask(null));
        assertEquals("", SensitiveLogMasker.mask(""));
    }
}
