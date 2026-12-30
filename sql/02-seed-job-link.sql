-- 9. jb_job_link 种子数据（真实岗位详情页，抓取自 2026-11-19）
-- 说明：这些都是公开招聘页面上抓到的真实岗位详情链接；薪资页面上没展示的统一写「面议」，
--      公司名页面未展示的写「未标注」，不做任何编造。

INSERT INTO `jb_job_link` (`job_name`, `company`, `city`, `salary`, `url`, `tags`, `source`)
VALUES
('前端工程师', '莱芙网络', '郑州', '面议',
 'https://m.zhipin.com/job_detail/b3849177e343d83c1nd43t-5E1JZ.html',
 '前端,小程序,移动端,Vue,JavaScript,兼容性', 'BOSS直聘'),

('全栈开发工程师（偏前端）', '郑州引力琥珀', '郑州', '面议',
 'https://m.zhipin.com/job_detail/b1007d4f89c9059f0nd83dm4GFtQ.html',
 '全栈,前端,Vue,后台管理,TypeScript', 'BOSS直聘'),

('小程序开发（全栈）', '词元映射', '郑州', '面议',
 'https://m.zhipin.com/job_detail/3bc60b27e7325b0603d-0tW1FVJW.html',
 '小程序,前端,全栈,云开发,接口联调', 'BOSS直聘'),

('前端开发工程师（小程序/AI工具方向）', '未标注', '郑州·金水', '9千-1.5万/月',
 'https://m.yupao.com/zhaogong/357468033.html',
 '前端,小程序,Vue,React,性能优化', '鱼泡直聘'),

('前端开发工程师', '河南老鬼企业管理咨询', '郑州·二七', '8千-1万/月',
 'https://m.yupao.com/zhaogong/377347097.html',
 '前端,H5,小程序,页面性能,兼容性', '鱼泡直聘'),

('系统开发工程师（资深 Java）', '蜜雪冰城', '郑州', '面议',
 'https://m.zhipin.com/job_detail/d5aedfa4f9ded1070nF42tu-EVZS.html',
 'Java,后端,高并发,Spring Boot,系统开发', 'BOSS直聘'),

('JAVA 开发（全栈要求）', '河南省风速科技', '郑州', '面议',
 'https://m.zhipin.com/job_detail/cbedabf8cc0aaf881Xd_39W1EFdY.html',
 'Java,全栈,Vue,前端,MySQL', 'BOSS直聘'),

('后端开发（信贷，微服务）', '软盟技术', '郑州', '面议',
 'https://m.zhipin.com/job_detail/9ab0fdafe2cd044d03Jz3tu7ElNU.html',
 'Java,后端,微服务,数据库', 'BOSS直聘'),

('中级 Java 开发工程师', '小金豆（金豆豆互联网）', '郑州', '面议',
 'https://www.zhipin.com/job_detail/847f8cfd743813031HR72t-4FVRT.html',
 'Java,后端,MySQL,接口开发', 'BOSS直聘'),

('全栈工程师（Java + Vue）', '河南应走信息技术', '郑州', '面议',
 'https://m.zhipin.com/gongsi/job/e7e8a650f28ea98903R73ty0FFc~.html',
 '全栈,Java,Vue,前后端对接', 'BOSS直聘'),

('鸿蒙开发工程师', '河南斌玖文化传媒', '郑州', '面议',
 'https://m.zhaopin.com/jobs/CCL1517121500J40829903301.htm?refcode=6512',
 '鸿蒙,HarmonyOS,ArkTS,移动端,应用开发', '智联招聘'),

('鸿蒙开发工程师', '合众伟奇科技股份', '郑州', '面议',
 'https://www.zhipin.com/job_detail/920652ed6ff4729203V939m0EFBV.html',
 '鸿蒙,HarmonyOS,移动应用,性能调优', 'BOSS直聘');
