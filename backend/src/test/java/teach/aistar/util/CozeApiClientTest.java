package teach.aistar.util;

import org.junit.jupiter.api.Test;
import teach.aistar.util.CozeApiClient.CozeApiException;

import static org.junit.jupiter.api.Assertions.*;

/** 扣子错误码翻译与异常提示的纯单测，不发起真实网络请求 */
class CozeApiClientTest {

    @Test
    void explainAuthErrors() {
        assertTrue(CozeApiClient.explain(4100, "authentication is invalid").contains("重新生成"));
        assertTrue(CozeApiClient.explain(4101, "The token you entered is incorrect").contains("已失效"));
        assertTrue(CozeApiClient.explain(4101, "no permission to access this resource").contains("权限"));
        assertTrue(CozeApiClient.isAuthError(4100));
        assertTrue(CozeApiClient.isAuthError(4101));
        assertFalse(CozeApiClient.isRetryable(4100));
        assertFalse(CozeApiClient.isRetryable(4101));
    }

    @Test
    void explainConfigErrors() {
        assertTrue(CozeApiClient.explain(4200, "workflow not published").contains("未发布"));
        assertTrue(CozeApiClient.explain(4000, "request parameter error").contains("参数错误"));
        assertTrue(CozeApiClient.explain(6003, "premium feature").contains("付费版"));
        assertTrue(CozeApiClient.isRetryable(4024));
        assertTrue(CozeApiClient.isRetryable(5000));
        assertTrue(CozeApiClient.isRetryable(4404));
    }

    @Test
    void multipartBodyContainsFileFieldAndBytes() {
        byte[] content = "%PDF-1.4 test".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        byte[] body = CozeApiClient.buildMultipartBody("BOUNDARY123", "resume.pdf", content);
        String text = new String(body, java.nio.charset.StandardCharsets.ISO_8859_1);
        assertTrue(text.startsWith("--BOUNDARY123\r\n"));
        assertTrue(text.contains("name=\"file\"; filename=\"resume.pdf\""));
        assertTrue(text.contains("Content-Type: application/pdf"));
        assertTrue(text.contains("%PDF-1.4 test"));
        assertTrue(text.endsWith("\r\n--BOUNDARY123--\r\n"));
    }

    @Test
    void safeFileNameFallsBackForNonAsciiOrNonPdf() {
        assertEquals("resume.pdf", CozeApiClient.safeFileName("resume-中文.pdf"));
        assertEquals("resume.pdf", CozeApiClient.safeFileName("notes.txt"));
        assertEquals("resume.pdf", CozeApiClient.safeFileName(null));
        assertEquals("my-resume_v2.pdf", CozeApiClient.safeFileName("my-resume_v2.pdf"));
    }

    @Test
    void exceptionIncludesLogIdAndHint() {
        CozeApiException ex = new CozeApiException(4100, "authentication is invalid",
                "20261230TESTLOGID", CozeApiClient.explain(4100, "authentication is invalid"));
        assertTrue(ex.getMessage().contains("code=4100"));
        assertTrue(ex.getMessage().contains("authentication is invalid"));
        assertTrue(ex.getMessage().contains("20261230TESTLOGID"));
        assertTrue(ex.getMessage().contains("处理建议"));
        assertEquals(4100, ex.getCode());
        assertEquals("20261230TESTLOGID", ex.getLogid());
        assertTrue(ex instanceof IllegalStateException);
    }
}
