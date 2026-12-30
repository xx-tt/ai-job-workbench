package teach.aistar.service;

import com.qiniu.common.QiniuException;
import com.qiniu.http.Response;
import com.qiniu.storage.Configuration;
import com.qiniu.storage.Region;
import com.qiniu.storage.UploadManager;
import com.qiniu.util.Auth;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.UUID;

/**
 * 七牛云对象存储：上传 PDF 并返回公网可访问的 URL
 * <p>
 * 扣子的文档解析节点只能读公网 URL，所以简历必须先上七牛。
 */
@Service
public class QiniuService {

    private static final Logger log = LoggerFactory.getLogger(QiniuService.class);

    @Value("${qiniu.access-key}")
    private String accessKey;

    @Value("${qiniu.secret-key}")
    private String secretKey;

    @Value("${qiniu.bucket}")
    private String bucket;

    /** 测试域名只支持 http，yml 里必须带 http:// 前缀 */
    @Value("${qiniu.domain}")
    private String domain;

    public String uploadFile(MultipartFile file) {
        try {
            String originalName = file.getOriginalFilename();
            String ext = "";
            if (originalName != null && originalName.contains(".")) {
                ext = originalName.substring(originalName.lastIndexOf("."));
            }
            String fileName = "resume/" + UUID.randomUUID().toString().replace("-", "") + ext;

            // 华南-广东区域
            Configuration cfg = new Configuration(Region.huanan());
            UploadManager uploadManager = new UploadManager(cfg);

            Auth auth = Auth.create(accessKey, secretKey);
            String upToken = auth.uploadToken(bucket);

            Response response = uploadManager.put(file.getBytes(), fileName, upToken);
            if (!response.isOK()) {
                throw new RuntimeException("七牛云上传失败，状态码：" + response.statusCode);
            }

            String fileUrl = domain + "/" + fileName;
            log.info("文件 {} 上传成功，URL: {}", originalName, fileUrl);

            // 等 CDN 传播完成，避免扣子报 link dead（测试域名失效时快速放弃，不再空等）
            waitUntilAccessible(fileUrl);
            return fileUrl;

        } catch (QiniuException e) {
            log.error("七牛云上传异常", e);
            throw new RuntimeException("七牛云上传失败：" + e.getMessage(), e);
        } catch (IOException e) {
            log.error("读取文件失败", e);
            throw new RuntimeException("读取文件失败：" + e.getMessage(), e);
        }
    }

    private void waitUntilAccessible(String fileUrl) {
        int maxRetries = 3;
        for (int i = 1; i <= maxRetries; i++) {
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(fileUrl).openConnection();
                conn.setRequestMethod("HEAD");
                conn.setConnectTimeout(3000);
                conn.setReadTimeout(3000);
                int code = conn.getResponseCode();
                conn.disconnect();
                if (code == 200) {
                    log.info("文件 URL 已可访问（第{}次检测）", i);
                    return;
                }
                log.warn("文件 URL 返回 {}，第 {}/{} 次检测", code, i, maxRetries);
            } catch (Exception e) {
                if (unreachable(e)) {
                    log.warn("文件 URL 无法连接（{}）：七牛测试域名可能已失效，跳过检测；解析改由扣子 file_id 完成",
                            e.getMessage());
                    return;
                }
                log.warn("文件 URL 检测异常（第{}/{}次）：{}", i, maxRetries, e.getMessage());
            }
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        log.warn("文件 URL 在 {} 次检测后仍未确认可访问", maxRetries);
    }

    /** 连接被拒绝 / 域名解析失败属于链路级不可达，继续重试没有意义 */
    private static boolean unreachable(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof java.net.ConnectException
                    || t instanceof java.net.UnknownHostException
                    || t instanceof java.net.NoRouteToHostException) {
                return true;
            }
        }
        return false;
    }
}
