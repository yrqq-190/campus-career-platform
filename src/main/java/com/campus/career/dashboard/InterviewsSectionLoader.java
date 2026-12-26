package com.campus.career.dashboard;

import org.springframework.stereotype.Component;

/**
 * 面试安排分区：只读聚合，不提供写操作。
 *
 * <p>T18b 的 interview / reminder 只读仓储尚未落库（本任务白名单禁止跨模块新建仓储），
 * 因此当前返回 null（EMPTY），不伪造面试数据；待 T18b 合入后在该分区接只读查询即可。
 */
@Component
public class InterviewsSectionLoader implements SectionLoader {

    @Override
    public DashboardSection section() {
        return DashboardSection.INTERVIEWS;
    }

    @Override
    public Object load(String studentId) {
        return null;
    }
}
