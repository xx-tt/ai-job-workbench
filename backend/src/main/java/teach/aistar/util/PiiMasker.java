package teach.aistar.util;

import teach.aistar.model.Resume;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 个人敏感信息（PII）屏蔽工具。
 * <p>
 * 与 {@link SensitiveLogMasker} 分工：这里负责「数据出库的展示面」——接口返回体、页面表格、
 * 复制/导出文本、以及发往大模型的入参文本；日志落盘仍由 SensitiveLogMasker 统一处理。
 * 掩码是单向的，不保留原文，也不提供还原方法；需要原文时走 /resume/{id}/reveal 按需揭示。
 * <p>
 * 规则（与日志侧保持一致，避免出现两套口径）：
 * 手机号 138****5678、邮箱 xi***@test.com、身份证 前6 + 8个* + 后4。
 */
public final class PiiMasker {

    private static final Pattern PHONE = Pattern.compile("(?<!\\d)1[3-9]\\d{9}(?!\\d)");
    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.-]+");
    /** 18 位身份证，末位允许 X；前后不能是数字，避免误伤 19 位工作流 ID */
    private static final Pattern ID_CARD = Pattern.compile("(?<!\\d)\\d{17}[\\dXx](?!\\d)");

    private PiiMasker() {
    }

    /** 对任意文本中的手机号 / 邮箱 / 身份证号做掩码（幂等：已是掩码的串不会再被改动） */
    public static String text(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        String out = PHONE.matcher(value).replaceAll(match -> {
            String s = match.group();
            return s.substring(0, 3) + "****" + s.substring(7);
        });
        out = EMAIL.matcher(out).replaceAll(match -> {
            String s = match.group();
            int at = s.indexOf('@');
            return (at > 1 ? s.substring(0, 2) : s.substring(0, 1)) + "***" + s.substring(at);
        });
        out = ID_CARD.matcher(out).replaceAll(match -> {
            String s = match.group();
            return s.substring(0, 6) + "********" + s.substring(14);
        });
        return out;
    }

    /** 姓名掩码：保留姓氏，其余用 * 代替；默认不启用，避免列表里无法区分多份简历 */
    public static String name(String value) {
        if (value == null || value.isBlank()) {
            return value;
        }
        String s = value.trim();
        if (s.length() == 1) {
            return s;
        }
        StringBuilder sb = new StringBuilder();
        sb.append(s.charAt(0));
        for (int i = 1; i < s.length(); i++) {
            sb.append('*');
        }
        return sb.toString();
    }

    /** 判断一个字段值是否已经是掩码态，用于防止「编辑时把 138****5678 写回库里覆盖原文」 */
    public static boolean isMasked(String value) {
        return value != null && value.contains("****");
    }

    /** 生成一份脱敏副本，原对象不动（业务层落库 / 送模型仍用原文） */
    public static Resume mask(Resume src, boolean maskName) {
        if (src == null) {
            return null;
        }
        Resume copy = new Resume();
        copy.setId(src.getId());
        copy.setXingming(maskName ? name(src.getXingming()) : src.getXingming());
        copy.setLianxi(text(src.getLianxi()));
        copy.setYouxiang(text(src.getYouxiang()));
        // 经历正文里也可能夹带手机号/邮箱，一并按文本规则处理
        copy.setBeijing(text(src.getBeijing()));
        copy.setJingli(text(src.getJingli()));
        copy.setYoushi(text(src.getYoushi()));
        copy.setFileUrl(src.getFileUrl());
        copy.setCreateTime(src.getCreateTime());
        return copy;
    }

    public static List<Resume> maskList(List<Resume> list, boolean maskName) {
        List<Resume> out = new ArrayList<>();
        if (list == null) {
            return out;
        }
        for (Resume item : list) {
            out.add(mask(item, maskName));
        }
        return out;
    }
}
