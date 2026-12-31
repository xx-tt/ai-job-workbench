package teach.aistar.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import teach.aistar.mapper.OwnerBackfillMapper;
import teach.aistar.mapper.UserMapper;
import teach.aistar.model.User;

/**
 * 启动初始化：
 * 1) jb_user 为空时按 ADMIN_USERNAME / ADMIN_PASSWORD 创建管理员（本地默认 admin / admin123456）；
 * 2) 把 owner_id 为空的历史数据回填到管理员账号（迁移脚本执行时管理员可能尚未创建）。
 */
@Component
public class AuthBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AuthBootstrap.class);

    private final UserMapper userMapper;
    private final OwnerBackfillMapper backfillMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuthProperties properties;

    public AuthBootstrap(UserMapper userMapper, OwnerBackfillMapper backfillMapper,
                         PasswordEncoder passwordEncoder, AuthProperties properties) {
        this.userMapper = userMapper;
        this.backfillMapper = backfillMapper;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        ensureAdmin();
        Integer adminId = userMapper.findFirstAdminId();
        if (adminId == null) {
            return;
        }
        int moved = backfillMapper.backfillAll(adminId);
        if (moved > 0) {
            log.info("存量数据归属回填完成：{} 条记录归到管理员账号 id={}", moved, adminId);
        }
    }

    private void ensureAdmin() {
        if (userMapper.count() > 0) {
            return;
        }
        String username = properties.getAdminUsername() == null ? "admin" : properties.getAdminUsername().trim();
        String password = properties.getAdminPassword();
        if (username.isEmpty() || password == null || password.length() < 6) {
            log.warn("未创建默认管理员：ADMIN_USERNAME 为空或 ADMIN_PASSWORD 少于 6 位");
            return;
        }
        User admin = new User();
        admin.setUsername(username);
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setNickname("管理员");
        admin.setRole("admin");
        admin.setStatus(1);
        userMapper.save(admin);
        log.info("已创建初始管理员账号 username={}（id={}）", username, admin.getId());
        if ("admin123456".equals(password)) {
            log.warn("默认管理员密码为 admin123456，仅限本地演示；部署前请通过环境变量 ADMIN_PASSWORD 修改");
        }
    }
}
