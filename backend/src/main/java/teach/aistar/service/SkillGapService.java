package teach.aistar.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import teach.aistar.mapper.JobMatchMapper;
import teach.aistar.mapper.SkillGapMapper;
import teach.aistar.model.JobMatch;
import teach.aistar.model.SkillGapMark;
import teach.aistar.util.WorkflowJsonUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 技能缺口清单：把历次岗位匹配的 gap_points 汇总去重，并叠加「已补」勾选状态
 */
@Service
public class SkillGapService {

    private static final Logger log = LoggerFactory.getLogger(SkillGapService.class);

    private final JobMatchMapper jobMatchMapper;
    private final SkillGapMapper skillGapMapper;

    public SkillGapService(JobMatchMapper jobMatchMapper, SkillGapMapper skillGapMapper) {
        this.jobMatchMapper = jobMatchMapper;
        this.skillGapMapper = skillGapMapper;
    }

    /** 聚合结果：{ total, doneCount, pendingCount, items:[{name,count,done,lastFrom}] } */
    public Map<String, Object> aggregate() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        Map<String, String> samples = new LinkedHashMap<>();

        for (JobMatch match : jobMatchMapper.findAll()) {
            for (String gap : parsePoints(match.getGapPoints())) {
                String name = normalize(gap);
                if (name.isEmpty()) {
                    continue;
                }
                counts.merge(name, 1, Integer::sum);
                samples.putIfAbsent(name, match.getResumeName() == null ? "" : match.getResumeName());
            }
        }

        Map<String, Boolean> doneMap = new LinkedHashMap<>();
        for (SkillGapMark mark : skillGapMapper.findAll()) {
            doneMap.put(mark.getName(), mark.getDone() != null && mark.getDone() == 1);
        }

        List<Map<String, Object>> items = new ArrayList<>();
        counts.forEach((name, count) -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", name);
            item.put("count", count);
            item.put("done", doneMap.getOrDefault(name, false));
            item.put("from", samples.getOrDefault(name, ""));
            items.add(item);
        });
        items.sort((a, b) -> {
            boolean doneA = (Boolean) a.get("done");
            boolean doneB = (Boolean) b.get("done");
            if (doneA != doneB) {
                return doneA ? 1 : -1;
            }
            return Integer.compare((Integer) b.get("count"), (Integer) a.get("count"));
        });

        int doneCount = (int) items.stream().filter(i -> (Boolean) i.get("done")).count();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total", items.size());
        data.put("doneCount", doneCount);
        data.put("pendingCount", items.size() - doneCount);
        data.put("items", items);
        return data;
    }

    /** 勾选 / 取消「已补齐」 */
    public Map<String, Object> toggle(String name, Boolean done) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("技能名不能为空");
        }
        String key = normalize(name);
        skillGapMapper.upsert(key, (done != null && done) ? 1 : 0);
        log.info("技能缺口标记 name={} done={}", key, done);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("name", key);
        data.put("done", done != null && done);
        return data;
    }

    /** gap_points 既可能是 JSON 数组，也可能是整段文本，两种都兼容 */
    private List<String> parsePoints(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (String item : WorkflowJsonUtils.toStringList(raw)) {
            if (item == null) {
                continue;
            }
            for (String line : item.split("\n")) {
                String text = line.replaceAll("^[\\s\\-•·*\\d.、)）]+", "").trim();
                if (!text.isEmpty()) {
                    result.add(text);
                }
            }
        }
        return result;
    }

    /** 归一化：去掉句首符号、压缩空白、限制长度，避免同义重复 */
    private String normalize(String text) {
        String value = text.replaceAll("^[\\s\\-•·*\\d.、)）]+", "")
                .replaceAll("[\\s\\u00A0]+", " ")
                .trim();
        return value.length() > 120 ? value.substring(0, 120) : value;
    }
}
