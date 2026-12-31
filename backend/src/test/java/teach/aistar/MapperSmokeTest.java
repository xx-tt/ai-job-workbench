package teach.aistar;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import teach.aistar.auth.AuthContext;
import teach.aistar.auth.AuthUser;
import teach.aistar.mapper.InterviewMapper;
import teach.aistar.mapper.JobMatchMapper;
import teach.aistar.mapper.ResumeMapper;
import teach.aistar.mapper.WeeklyReportMapper;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * 阶段2 冒烟测试：验证 4 个 Mapper 能注入、SQL 能执行、表结构对得上
 * <p>
 * 只做只读查询，不往库里写脏数据。
 */
@SpringBootTest
class MapperSmokeTest {

    @Autowired
    private ResumeMapper resumeMapper;

    @Autowired
    private JobMatchMapper jobMatchMapper;

    @Autowired
    private InterviewMapper interviewMapper;

    @Autowired
    private WeeklyReportMapper weeklyReportMapper;

    @BeforeEach
    void setUpAuth() {
        // 阶段①起 Mapper 读写都按 owner_id 隔离，冒烟测试模拟管理员上下文
        AuthContext.set(AuthUser.builder().userId(1).username("admin").role("admin").ownerId(1).build());
    }

    @AfterEach
    void clearAuth() {
        AuthContext.clear();
    }

    @Test
    void allMappersShouldWork() {
        assertNotNull(resumeMapper.findAll(), "jb_resume 查询失败");
        assertNotNull(resumeMapper.count(), "jb_resume count 失败");

        assertNotNull(jobMatchMapper.findAll(), "jb_job_match 查询失败");
        assertNotNull(jobMatchMapper.count(), "jb_job_match count 失败");

        assertNotNull(interviewMapper.findAll(), "jb_interview 查询失败");
        assertNotNull(interviewMapper.count(), "jb_interview count 失败");

        assertNotNull(weeklyReportMapper.findAll(), "jb_weekly_report 查询失败");

        System.out.println("[SMOKE] 简历数=" + resumeMapper.count()
                + " 匹配数=" + jobMatchMapper.count()
                + " 面试数=" + interviewMapper.count());
    }
}
