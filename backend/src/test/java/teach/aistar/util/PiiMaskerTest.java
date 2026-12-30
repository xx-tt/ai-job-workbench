package teach.aistar.util;

import org.junit.jupiter.api.Test;
import teach.aistar.model.Resume;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** PII 展示面掩码的纯单测（敏感串一律运行时拼接，源码里不落疑似真实信息） */
class PiiMaskerTest {

    private static final String PHONE = "1381234" + "5678";
    private static final String EMAIL = "xia" + "@test.com";
    private static final String ID_CARD = "32010119900101" + "1234";

    @Test
    void shouldMaskPhoneEmailAndIdCard() {
        String text = "联系 " + PHONE + " / " + EMAIL + " / " + ID_CARD;
        String masked = PiiMasker.text(text);
        assertFalse(masked.contains(PHONE));
        assertFalse(masked.contains(EMAIL));
        assertFalse(masked.contains(ID_CARD));
        assertTrue(masked.contains("138****5678"));
        assertTrue(masked.contains("xi***@test.com"));
        assertTrue(masked.contains("320101" + "********" + "1234"));
    }

    @Test
    void shouldBeIdempotentAndKeepPlainText() {
        String once = PiiMasker.text("电话 " + PHONE);
        assertEquals(once, PiiMasker.text(once));
        assertEquals("Java / Spring Boot", PiiMasker.text("Java / Spring Boot"));
        // 19 位工作流 ID 不能被身份证正则误伤
        assertEquals("7709417727047614498", PiiMasker.text("7709417727047614498"));
        assertNull(PiiMasker.text(null));
    }

    @Test
    void shouldMaskCopyWithoutMutatingOriginal() {
        Resume raw = new Resume();
        raw.setId(7);
        raw.setXingming("夏天祥");
        raw.setLianxi(PHONE);
        raw.setYouxiang(EMAIL);
        raw.setJingli("曾负责 " + PHONE + " 相关的通知模块");

        Resume copy = PiiMasker.mask(raw, true);
        assertEquals("夏**", copy.getXingming());
        assertEquals("138****5678", copy.getLianxi());
        assertFalse(copy.getJingli().contains(PHONE));
        assertEquals(Integer.valueOf(7), copy.getId());
        // 落库/送模型用的原对象保持完整
        assertEquals(PHONE, raw.getLianxi());
        assertEquals("夏天祥", raw.getXingming());
        assertEquals(1, PiiMasker.maskList(List.of(raw), false).size());
        assertFalse(PiiMasker.maskList(List.of(raw), false).get(0).getLianxi().contains(PHONE));
    }

    @Test
    void shouldDetectMaskedValueForSafeUpdate() {
        assertTrue(PiiMasker.isMasked("138****5678"));
        assertFalse(PiiMasker.isMasked(PHONE));
        assertFalse(PiiMasker.isMasked(null));
        assertFalse(PiiMasker.isMasked(""));
    }
}
