package teach.aistar.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import teach.aistar.mapper.ApplicationMapper;
import teach.aistar.mapper.ResumeMapper;
import teach.aistar.model.Application;
import teach.aistar.model.Resume;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 投递追踪：看板式投递记录，stage 即看板列
 */
@Service
public class ApplicationService {

    private static final Logger log = LoggerFactory.getLogger(ApplicationService.class);

    /** 看板列顺序与中文名，前端按这个渲染 */
    private static final List<String> STAGES = List.of("to_apply", "applied", "first", "second", "offer", "rejected");
    private static final Map<String, String> STAGE_NAMES = new LinkedHashMap<>();

    static {
        STAGE_NAMES.put("to_apply", "待投递");
        STAGE_NAMES.put("applied", "已投递");
        STAGE_NAMES.put("first", "一面");
        STAGE_NAMES.put("second", "二面");
        STAGE_NAMES.put("offer", "Offer");
        STAGE_NAMES.put("rejected", "已挂");
    }

    private final ApplicationMapper mapper;
    private final ResumeMapper resumeMapper;

    public ApplicationService(ApplicationMapper mapper, ResumeMapper resumeMapper) {
        this.mapper = mapper;
        this.resumeMapper = resumeMapper;
    }

    public List<Application> list(String stage) {
        List<Application> all = mapper.findAll();
        if (stage == null || stage.isBlank()) {
            return all;
        }
        return all.stream().filter(a -> stage.equals(a.getStage())).toList();
    }

    public Application getById(Integer id) {
        Application application = mapper.findById(id);
        if (application == null) {
            throw new IllegalArgumentException("投递记录不存在：" + id);
        }
        return application;
    }

    @Transactional
    public Application save(Application application) {
        validate(application);
        if (application.getStage() == null || application.getStage().isBlank()) {
            application.setStage("to_apply");
        }
        fillResumeName(application);
        mapper.save(application);
        log.info("新增投递 id={} {} - {}", application.getId(), application.getCompany(), application.getJobTitle());
        return mapper.findById(application.getId());
    }

    @Transactional
    public Application update(Integer id, Application application) {
        getById(id);
        application.setId(id);
        validate(application);
        if (application.getStage() == null || application.getStage().isBlank()) {
            application.setStage("to_apply");
        }
        fillResumeName(application);
        mapper.update(application);
        return mapper.findById(id);
    }

    @Transactional
    public void moveStage(Integer id, String stage) {
        getById(id);
        if (!STAGES.contains(stage)) {
            throw new IllegalArgumentException("未知阶段：" + stage);
        }
        mapper.updateStage(id, stage);
        log.info("投递 id={} 阶段更新为 {}", id, stage);
    }

    @Transactional
    public void delete(Integer id) {
        if (mapper.deleteById(id) == 0) {
            throw new IllegalArgumentException("投递记录不存在：" + id);
        }
        log.info("删除投递 id={}", id);
    }

    /** 看板统计：每列条数 + 总条数 + Offer 率 + 渠道分布 */
    public Map<String, Object> stats() {
        List<Application> all = mapper.findAll();
        Map<String, Object> data = new LinkedHashMap<>();
        Map<String, Integer> counts = new LinkedHashMap<>();
        STAGES.forEach(stage -> counts.put(stage, 0));
        Map<String, Integer> channels = new LinkedHashMap<>();
        for (Application a : all) {
            counts.merge(a.getStage() == null ? "to_apply" : a.getStage(), 1, Integer::sum);
            String channel = a.getChannel() == null || a.getChannel().isBlank() ? "未填" : a.getChannel().trim();
            channels.merge(channel, 1, Integer::sum);
        }
        data.put("total", all.size());
        data.put("stages", STAGES.stream().map(stage -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("key", stage);
            item.put("name", STAGE_NAMES.get(stage));
            item.put("count", counts.getOrDefault(stage, 0));
            return item;
        }).toList());

        // Offer 率 = offer / (已投递及之后的所有条数)，全为 0 时避免除零
        int applied = counts.getOrDefault("applied", 0) + counts.getOrDefault("first", 0)
                + counts.getOrDefault("second", 0) + counts.getOrDefault("offer", 0)
                + counts.getOrDefault("rejected", 0);
        int offers = counts.getOrDefault("offer", 0);
        data.put("offerRate", applied == 0 ? 0 : Math.round(offers * 100.0 / applied));

        data.put("channels", new ArrayList<>(channels.entrySet().stream()
                .map(e -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("name", e.getKey());
                    item.put("count", e.getValue());
                    return item;
                }).toList()));
        return data;
    }

    private void validate(Application application) {
        if (application == null) {
            throw new IllegalArgumentException("请求体不能为空");
        }
        if (application.getCompany() == null || application.getCompany().isBlank()) {
            throw new IllegalArgumentException("公司名称不能为空");
        }
        if (application.getJobTitle() == null || application.getJobTitle().isBlank()) {
            throw new IllegalArgumentException("岗位名称不能为空");
        }
        if (application.getStage() != null && !application.getStage().isBlank()
                && !STAGES.contains(application.getStage())) {
            throw new IllegalArgumentException("未知阶段：" + application.getStage());
        }
        application.setCompany(application.getCompany().trim());
        application.setJobTitle(application.getJobTitle().trim());
    }

    /** 关联简历时，用简历姓名覆盖 resumeName，避免前后不一致 */
    private void fillResumeName(Application application) {
        if (application.getResumeId() == null) {
            return;
        }
        Resume resume = resumeMapper.findById(application.getResumeId());
        if (resume == null) {
            throw new IllegalArgumentException("关联的简历不存在：" + application.getResumeId());
        }
        application.setResumeName(resume.getXingming());
    }
}
