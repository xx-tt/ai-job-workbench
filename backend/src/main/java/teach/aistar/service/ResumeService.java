package teach.aistar.service;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import teach.aistar.config.CozeProperties;
import teach.aistar.config.PiiProperties;
import teach.aistar.mapper.ApplicationMapper;
import teach.aistar.mapper.CareerPlanMapper;
import teach.aistar.mapper.InterviewMapper;
import teach.aistar.mapper.JobMatchMapper;
import teach.aistar.mapper.ResumeMapper;
import teach.aistar.model.Resume;
import teach.aistar.model.WorkflowRunResult;
import teach.aistar.util.CozeApiClient;
import teach.aistar.util.PiiMasker;
import teach.aistar.util.WorkflowJsonUtils;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 页面1「AI 简历解析」的业务链路：
 * PDF → 扣子文件服务 file_id → 扣子 W1 工作流（入参 jianli）→ 解析 output_list → 落库
 * <p>
 * 七牛云上传保留为可选的 URL 留存：七牛测试域名如果被回收（解析到 127.0.0.1/连接被拒），
 * W1 依然可以通过扣子 file_id 读取 PDF，不再出现「未提供具体简历内容」的空解析。
 */
@Service
public class ResumeService {

    private static final Logger log = LoggerFactory.getLogger(ResumeService.class);

    private final CozeWorkflowService workflowService;
    private final CozeProperties properties;
    private final PiiProperties piiProperties;
    private final CozeApiClient cozeApiClient;
    private final QiniuService qiniuService;
    private final ResumeMapper resumeMapper;
    private final JobMatchMapper jobMatchMapper;
    private final InterviewMapper interviewMapper;
    private final CareerPlanMapper careerPlanMapper;
    private final ApplicationMapper applicationMapper;

    public ResumeService(CozeWorkflowService workflowService, CozeProperties properties,
                         PiiProperties piiProperties, CozeApiClient cozeApiClient, QiniuService qiniuService,
                         ResumeMapper resumeMapper, JobMatchMapper jobMatchMapper, InterviewMapper interviewMapper,
                         CareerPlanMapper careerPlanMapper, ApplicationMapper applicationMapper) {
        this.workflowService = workflowService;
        this.properties = properties;
        this.piiProperties = piiProperties;
        this.cozeApiClient = cozeApiClient;
        this.qiniuService = qiniuService;
        this.resumeMapper = resumeMapper;
        this.jobMatchMapper = jobMatchMapper;
        this.interviewMapper = interviewMapper;
        this.careerPlanMapper = careerPlanMapper;
        this.applicationMapper = applicationMapper;
    }

    /** 上传并解析简历（默认只预览，不入库；preview=false 时沿用旧的直接入库行为） */
    public Map<String, Object> uploadAndParse(List<MultipartFile> files) {
        return uploadAndParse(files, true);
    }

    /** 上传并解析简历，preview=true 时只回传解析结果供页面确认 */
    public Map<String, Object> uploadAndParse(List<MultipartFile> files, boolean preview) {
        if (files == null || files.isEmpty()) {
            throw new IllegalArgumentException("请先选择要解析的 PDF 简历");
        }

        // 1. 逐个上传：主通道走扣子文件服务拿 file_id（不依赖公网域名）；七牛仅做可选留存，失败不阻断
        List<String> fileIds = new ArrayList<>();
        List<String> urls = new ArrayList<>();
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) {
                continue;
            }
            String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
            if (!name.toLowerCase().endsWith(".pdf")) {
                throw new IllegalArgumentException("只支持 PDF 简历文件：" + name);
            }
            final byte[] bytes;
            try {
                bytes = file.getBytes();
            } catch (IOException e) {
                throw new IllegalStateException("读取上传文件失败：" + name, e);
            }
            fileIds.add(cozeApiClient.uploadFile(bytes, name));
            String url = null;
            try {
                url = qiniuService.uploadFile(file);
            } catch (Exception e) {
                log.warn("七牛上传失败，已跳过（解析改由扣子 file_id 完成）：{}", e.getMessage());
            }
            urls.add(url == null ? "" : url);
        }
        if (fileIds.isEmpty()) {
            throw new IllegalArgumentException("没有可解析的文件");
        }

        // 2. 调 W1：开始节点参数名为 jianli（Array<File>），元素用扣子 file_id 引用
        List<String> fileRefs = new ArrayList<>();
        for (String fileId : fileIds) {
            fileRefs.add("{\"file_id\":\"" + fileId + "\"}");
        }
        WorkflowRunResult result = workflowService.run(
                properties.getWorkFlowResumeId(),
                Map.of("jianli", fileRefs)
        );
        if (!result.isSuccess()) {
            throw new IllegalStateException("简历解析工作流执行失败：" + result.getMsg());
        }

        // 3. 解析结束节点输出：{"output_list":[{...}]}
        JSONArray outputList = WorkflowJsonUtils.asArray(result.getData(), "output_list");
        List<Resume> parsed = new ArrayList<>();
        if (outputList != null) {
            for (int i = 0; i < outputList.size(); i++) {
                JSONObject item = outputList.getJSONObject(i);
                if (item == null) {
                    continue;
                }
                Resume resume = new Resume();
                resume.setXingming(WorkflowJsonUtils.getString(item, "xingming", "未识别"));
                resume.setLianxi(WorkflowJsonUtils.getString(item, "lianxi", ""));
                resume.setYouxiang(WorkflowJsonUtils.getString(item, "youxiang", ""));
                resume.setBeijing(WorkflowJsonUtils.getString(item, "beijing", ""));
                resume.setJingli(WorkflowJsonUtils.getString(item, "jingli", ""));
                resume.setYoushi(WorkflowJsonUtils.getString(item, "youshi", ""));
                // 多文件时按顺序取七牛 URL，七牛不可用则留空（解析不依赖它）
                String fileUrl = i < urls.size() ? urls.get(i) : "";
                resume.setFileUrl(fileUrl == null || fileUrl.isBlank() ? null : fileUrl);
                parsed.add(resume);
            }
        }

        List<Resume> saved = new ArrayList<>();
        if (!preview) {
            parsed.forEach(item -> {
                if (resumeMapper.save(item) > 0) {
                    saved.add(item);
                }
            });
        }
        log.info("本次解析 {} 条，preview={}，入库 {} 条", parsed.size(), preview, saved.size());

        Map<String, Object> data = new HashMap<>();
        data.put("success", true);
        data.put("preview", preview);
        data.put("parsedCount", parsed.size());
        data.put("savedCount", saved.size());
        data.put("parsed", parsed);
        data.put("resumes", preview ? parsed : saved);
        // 工作流原始返回同样含手机号，调试区只给脱敏后的结构，避免绕过展示层拿到明文
        Object raw = result.getData();
        data.put("raw", raw == null ? null : JSON.parse(PiiMasker.text(JSON.toJSONString(raw))));
        data.put("rawData", PiiMasker.text(result.getRawData()));
        data.put("debugUrl", result.getDebugUrl());
        data.put("cost", result.getCost());
        if (parsed.isEmpty()) {
            data.put("msg", "工作流执行成功，但没有解析出简历内容，请检查 PDF 是否为文本型简历");
        } else if (preview) {
            data.put("msg", "解析完成，请核对字段后确认入库");
        }
        return data;
    }

    /** 确认入库：把预览页确认过的简历写入简历库 */
    public List<Resume> saveParsed(List<Resume> list) {
        if (list == null || list.isEmpty()) {
            throw new IllegalArgumentException("没有待入库的简历");
        }
        List<Resume> saved = new ArrayList<>();
        for (Resume item : list) {
            if (item == null) {
                continue;
            }
            if (item.getXingming() == null || item.getXingming().trim().isEmpty()) {
                item.setXingming("未识别");
            }
            item.setId(null);
            if (resumeMapper.save(item) > 0) {
                saved.add(resumeMapper.findById(item.getId()));
            }
        }
        log.info("确认入库 {} 份简历", saved.size());
        return maskOut(saved);
    }

    /** 在线编辑简历结构化字段 */
    public Resume update(Integer id, Resume payload) {
        Resume exist = getById(id);
        if (payload == null) {
            throw new IllegalArgumentException("没有要保存的内容");
        }
        if (payload.getXingming() == null || payload.getXingming().trim().isEmpty()) {
            throw new IllegalArgumentException("姓名不能为空");
        }
        // 列表默认返回掩码值；若编辑弹窗未按需揭示就直接保存，掩码不能覆盖库里的原文
        exist.setXingming(keepIfMasked(payload.getXingming(), exist.getXingming()).trim());
        exist.setLianxi(keepIfMasked(nullToEmpty(payload.getLianxi()), exist.getLianxi()));
        exist.setYouxiang(keepIfMasked(nullToEmpty(payload.getYouxiang()), exist.getYouxiang()));
        exist.setBeijing(nullToEmpty(payload.getBeijing()));
        exist.setJingli(nullToEmpty(payload.getJingli()));
        exist.setYoushi(nullToEmpty(payload.getYoushi()));
        resumeMapper.update(exist);
        log.info("简历 id={} 已在线编辑", id);
        return maskOutOne(resumeMapper.findById(id));
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    /** 传入值是掩码态时沿用库中原值，防止「展示脱敏 → 编辑保存 → 掩码回写」把真实信息洗掉 */
    private String keepIfMasked(String incoming, String original) {
        return PiiMasker.isMasked(incoming) ? original : incoming;
    }

    /** 对外读取统一走脱敏副本；关闭开关时原样返回（便于本地调试） */
    private List<Resume> maskOut(List<Resume> list) {
        if (piiProperties == null || !piiProperties.isEnabled()) {
            return list;
        }
        return PiiMasker.maskList(list, piiProperties.isMaskName());
    }

    private Resume maskOutOne(Resume resume) {
        if (resume == null || piiProperties == null || !piiProperties.isEnabled()) {
            return resume;
        }
        return PiiMasker.mask(resume, piiProperties.isMaskName());
    }

    /** 读取接口用的单份脱敏副本 */
    public Resume getMaskedById(Integer id) {
        return maskOutOne(getById(id));
    }

    /**
     * 按需揭示原文：编辑、核对等确需明文的场景才调用，并留下审计日志。
     * 这是「展示脱敏」之外唯一拿到原文的入口，便于后续接登录鉴权时收敛权限。
     */
    public Resume reveal(Integer id) {
        if (piiProperties != null && !piiProperties.isRevealEnabled()) {
            throw new IllegalStateException("管理员已关闭敏感信息查看，请联系维护者");
        }
        Resume resume = getById(id);
        log.info("敏感信息按需揭示：简历 id={}（仅本地审计日志，不记录字段内容）", id);
        return resume;
    }

    public List<Resume> list() {
        return maskOut(resumeMapper.findAll());
    }

    /** 内部业务使用：岗位匹配 / 模拟面试 / 岗位推荐要用完整原文拼 resume_text */
    public Resume getById(Integer id) {
        Resume resume = resumeMapper.findById(id);
        if (resume == null) {
            throw new IllegalArgumentException("简历不存在：" + id);
        }
        return resume;
    }

    /** 删除一份简历（历史匹配/面试记录保留，但解除对它的引用；不再重排 id，保证引用始终一致） */
    public void delete(Integer id) {
        if (id == null) {
            throw new IllegalArgumentException("请指定要删除的简历 id");
        }
        if (resumeMapper.findById(id) == null) {
            throw new IllegalArgumentException("简历不存在：" + id);
        }
        resumeMapper.deleteById(id);
        // 历史记录里的 resume_id 若仍指向已删简历会造成「id 与姓名对不上」，这里统一解绑
        int matchCleared = jobMatchMapper.clearResumeRef(id);
        int interviewCleared = interviewMapper.clearResumeRef(id);
        int careerCleared = careerPlanMapper.clearResumeRef(id);
        int applicationCleared = applicationMapper.clearResumeRef(id);
        log.info("删除简历 id={}，解绑匹配 {} 条、面试 {} 条、推荐 {} 条、投递 {} 条",
                id, matchCleared, interviewCleared, careerCleared, applicationCleared);
    }
}
