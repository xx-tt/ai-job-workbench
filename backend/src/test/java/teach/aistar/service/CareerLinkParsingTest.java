package teach.aistar.service;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * W5 岗位链接解析的单元测试：确认「空结果 / 缺 url / 正常结果」三种情况的判定。
 * <p>
 * 只用反射调私有方法，不启动 Spring，不依赖数据库和扣子工作流。
 */
class CareerLinkParsingTest {

    private boolean invokeIsEmpty(Object links) throws Exception {
        Method method = CareerService.class.getDeclaredMethod("isEmptyLinks", Object.class);
        method.setAccessible(true);
        Object target = method.getDeclaringClass().getDeclaredConstructor(
                CozeWorkflowService.class,
                teach.aistar.config.CozeProperties.class,
                ResumeService.class,
                teach.aistar.mapper.CareerPlanMapper.class,
                teach.aistar.mapper.JobMarketMapper.class
        ).newInstance(null, null, null, null, null);
        return (boolean) method.invoke(target, links);
    }

    @Test
    void nullLinksIsEmpty() throws Exception {
        assertTrue(invokeIsEmpty(null), "null 应判为空");
    }

    @Test
    void blankArrayIsEmpty() throws Exception {
        assertTrue(invokeIsEmpty("[]"), "空数组应判为空");
    }

    @Test
    void itemsWithoutUrlIsEmpty() throws Exception {
        assertTrue(invokeIsEmpty("[{\"job\":\"前端开发工程师\"}]"), "没有 url 应判为空");
    }

    @Test
    void normalLinksIsNotEmpty() throws Exception {
        Object links = "[{\"job\":\"前端开发工程师\",\"url\":\"https://www.zhaopin.com/jobdetail/1.htm\"}]";
        assertFalse(invokeIsEmpty(links), "带 url 的岗位链接应判为有效");
    }

    @Test
    void objectWithJobLinksIsNotEmpty() throws Exception {
        Object links = "{\"job_links\":[{\"job\":\"Java开发\",\"url\":\"https://m.zhipin.com/job_detail/x.html\"}]}";
        assertFalse(invokeIsEmpty(links), "job_links 包装形态也应识别");
    }
}
