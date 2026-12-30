package teach.aistar.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import teach.aistar.mapper.JdLibraryMapper;
import teach.aistar.model.JdTemplate;

import java.util.List;

/**
 * JD 库：常用岗位 JD 的增删改查，供岗位匹配 / 模拟面试复用
 */
@Service
public class JdLibraryService {

    private static final Logger log = LoggerFactory.getLogger(JdLibraryService.class);

    private final JdLibraryMapper mapper;

    public JdLibraryService(JdLibraryMapper mapper) {
        this.mapper = mapper;
    }

    public List<JdTemplate> list(String keyword) {
        List<JdTemplate> all = mapper.findAll();
        if (keyword == null || keyword.isBlank()) {
            return all;
        }
        String kw = keyword.trim().toLowerCase();
        return all.stream()
                .filter(t -> contains(t.getTitle(), kw) || contains(t.getCompany(), kw) || contains(t.getContent(), kw))
                .toList();
    }

    public JdTemplate getById(Integer id) {
        JdTemplate template = mapper.findById(id);
        if (template == null) {
            throw new IllegalArgumentException("JD 不存在：" + id);
        }
        return template;
    }

    @Transactional
    public JdTemplate save(JdTemplate template) {
        validate(template);
        mapper.save(template);
        log.info("新增 JD 模板 id={} title={}", template.getId(), template.getTitle());
        return mapper.findById(template.getId());
    }

    @Transactional
    public JdTemplate update(Integer id, JdTemplate template) {
        getById(id);
        template.setId(id);
        validate(template);
        mapper.update(template);
        return mapper.findById(id);
    }

    @Transactional
    public void delete(Integer id) {
        if (mapper.deleteById(id) == 0) {
            throw new IllegalArgumentException("JD 不存在：" + id);
        }
        log.info("删除 JD 模板 id={}", id);
    }

    public Integer count() {
        return mapper.count() == null ? 0 : mapper.count();
    }

    private void validate(JdTemplate template) {
        if (template == null) {
            throw new IllegalArgumentException("请求体不能为空");
        }
        if (template.getTitle() == null || template.getTitle().isBlank()) {
            throw new IllegalArgumentException("岗位名称不能为空");
        }
        if (template.getContent() == null || template.getContent().isBlank()) {
            throw new IllegalArgumentException("JD 正文不能为空");
        }
        template.setTitle(template.getTitle().trim());
    }

    private boolean contains(String text, String kw) {
        return text != null && text.toLowerCase().contains(kw);
    }
}
