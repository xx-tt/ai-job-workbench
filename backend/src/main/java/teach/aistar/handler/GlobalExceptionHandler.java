package teach.aistar.handler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import teach.aistar.auth.AuthException;
import teach.aistar.model.Result;

/**
 * 全局异常处理：保证前端永远拿到 {code,msg,data} 结构，不会白屏
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 认证 / 授权类错误：按异常自带状态码返回（401 未登录、409 用户名冲突等） */
    @ExceptionHandler(AuthException.class)
    public ResponseEntity<Result<Void>> handleAuth(AuthException e) {
        log.warn("认证/授权异常: {}", e.getMessage());
        return ResponseEntity.status(e.getStatus())
                .body(Result.fail(e.getStatus(), e.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> handleIllegalArgument(IllegalArgumentException e) {
        log.warn("参数异常: {}", e.getMessage());
        return Result.fail(400, e.getMessage() == null ? "参数不正确" : e.getMessage());
    }

    @ExceptionHandler({MaxUploadSizeExceededException.class, MultipartException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> handleUpload(Exception e) {
        log.warn("上传异常: {}", e.getMessage());
        return Result.fail(400, "文件上传失败：文件过大或格式不支持");
    }

    /** 没带文件字段时给出明确提示，而不是落进「系统异常」 */
    @ExceptionHandler({MissingServletRequestPartException.class, MissingServletRequestParameterException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> handleMissingPart(Exception e) {
        log.warn("缺少请求参数: {}", e.getMessage());
        return Result.fail(400, "请选择要上传的文件（字段名 files）");
    }

    /** SSE / 异步请求被客户端主动断开：属正常现象，不按系统异常刷 ERROR 栈 */
    @ExceptionHandler(AsyncRequestNotUsableException.class)
    public void handleClientDisconnect(AsyncRequestNotUsableException e) {
        log.debug("客户端已断开异步连接: {}", e.getMessage());
    }

    /** 工作流未配置 / 上游工作流失败：503 + 原始提示，前端直接展示这句话 */
    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public Result<Void> handleIllegalState(IllegalStateException e) {
        log.warn("业务状态异常: {}", e.getMessage());
        return Result.fail(503, e.getMessage() == null ? "服务暂不可用" : e.getMessage());
    }

    /** 扣子侧限流 / 内部临时错误：给前端能看懂的中文提示和对应状态码，而不是一句“系统异常” */
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Result<Void>> handleRuntime(RuntimeException e) {
        String msg = e.getMessage() == null ? "" : e.getMessage();
        if (msg.contains("4024") || msg.contains("rate-limited")) {
            log.warn("扣子插件限流: {}", msg);
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(Result.fail(429, "扣子搜索插件被限流了，等 10 秒左右再点一次「AI 生成岗位推荐」"));
        }
        if (msg.contains("code=5000") || msg.contains("unexpected internal error")) {
            log.warn("扣子工作流临时故障: {}", msg);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Result.fail(503, "扣子工作流服务端临时故障，稍等一会儿再试"));
        }
        log.error("系统异常", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Result.fail(500, "系统异常：" + (msg.isBlank() ? e.getClass().getSimpleName() : msg)));
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public Result<Void> handleException(Exception e) {
        log.error("系统异常", e);
        return Result.fail(500, "系统异常：" + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
    }
}
