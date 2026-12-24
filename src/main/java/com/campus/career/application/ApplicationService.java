package com.campus.career.application;

import com.campus.career.common.BusinessException;
import com.campus.career.common.ErrorCode;
import com.campus.career.job.JobCatalog;
import com.campus.career.job.JobPosting;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * M4 投递登记与状态流转业务层（T14 成功路径 + T15 重复/非法流转校验）。
 *
 * <p>判定顺序固定：
 * <ul>
 *   <li>创建：jobId 缺失 → jobId 无法解析 → 原子插入（唯一键冲突 409 ALREADY_APPLIED），前两步不过不写库；</li>
 *   <li>流转：目标状态非法 → 记录不存在/非本人（合并 404，不暴露存在性）→ 状态机校验（409）→ 乐观锁更新。</li>
 * </ul>
 * 状态机规则按 spec §4.1 全量落表；按 docs/review/mvp2-task-boundaries.md 边界 3
 * 不做自动过期，只允许显式流转。
 */
@Service
public class ApplicationService {

    private final ApplicationRepository repository;
    private final Optional<JobIdResolver> jobIdResolver;

    public ApplicationService(ApplicationRepository repository,
                              Optional<JobIdResolver> jobIdResolver) {
        this.repository = repository;
        this.jobIdResolver = jobIdResolver;
    }

    /**
     * 登记投递（成功路径 + 重复登记拦截）。
     *
     * @throws BusinessException jobId 缺失 / status 非 APPLIED → 400 INVALID_ARGUMENT；
     *                           jobId 无法解析 → 400 INVALID_JOB_ID；
     *                           同学生同岗位重复（含并发）→ 409 ALREADY_APPLIED
     */
    public JobApplication create(String studentId, String jobId, String requestedStatus) {
        if (jobId == null || jobId.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_ARGUMENT, "jobId 不能为空");
        }
        if (requestedStatus != null && !requestedStatus.isBlank()
                && !ApplicationStatus.APPLIED.name().equals(requestedStatus.trim())) {
            throw new BusinessException(ErrorCode.INVALID_ARGUMENT, "status 仅支持 APPLIED");
        }
        JobPosting job = resolveJob(jobId.trim());
        OffsetDateTime now = OffsetDateTime.now();
        JobApplication application = new JobApplication(
                repository.nextId(),
                studentId,
                job.jobId(),
                job.title(),
                ApplicationStatus.APPLIED.name(),
                now,
                now,
                0);
        if (!repository.insertIfAbsent(application)) {
            throw new BusinessException(ErrorCode.ALREADY_APPLIED);
        }
        return application;
    }

    /**
     * 更新投递状态（PATCH /api/v1/applications/{applicationId}）。
     *
     * <p>路径指名他人记录按 404 RESOURCE_NOT_FOUND 处理，与「记录不存在」同一响应，不暴露存在性。
     *
     * @throws BusinessException 状态值未知/缺失 → 400 INVALID_ARGUMENT；
     *                           记录不存在或非本人 → 404 RESOURCE_NOT_FOUND；
     *                           非法流转或乐观锁冲突 → 409 INVALID_STATUS_TRANSITION（状态不变）
     */
    public JobApplication updateStatus(String studentId, String applicationId, String targetCode) {
        if (targetCode == null || targetCode.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_ARGUMENT, "status 不能为空");
        }
        ApplicationStatus target = ApplicationStatus.fromCode(targetCode)
                .orElseThrow(() -> new BusinessException(
                        ErrorCode.INVALID_ARGUMENT, "status 取值非法"));

        JobApplication application = repository.findById(applicationId)
                .filter(saved -> saved.studentId().equals(studentId))
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));

        ApplicationStatus current = ApplicationStatus.fromCode(application.status())
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_STATUS_TRANSITION));
        if (!current.canTransitionTo(target)) {
            throw new BusinessException(ErrorCode.INVALID_STATUS_TRANSITION);
        }

        OffsetDateTime updatedAt = OffsetDateTime.now();
        if (!updatedAt.isAfter(application.updatedAt())) {
            // 保证同一毫秒内的连续合法流转也满足 MVP2-M4-4「updatedAt 变化」
            updatedAt = application.updatedAt().plusNanos(1000);
        }
        JobApplication updated = new JobApplication(
                application.applicationId(),
                application.studentId(),
                application.jobId(),
                application.jobTitle(),
                target.name(),
                application.createdAt(),
                updatedAt,
                application.version() + 1);
        if (!repository.updateWithVersion(updated, application.version())) {
            throw new BusinessException(ErrorCode.INVALID_STATUS_TRANSITION);
        }
        return updated;
    }

    /**
     * 解析 jobId；解析失败返 400 INVALID_JOB_ID（不是 404），不写库。
     *
     * <p>mysql profile 下先经 {@link JobIdResolver}（D-5 静态映射）校验；
     * 默认 profile 无该 bean，直接按 {@link JobCatalog} 解析。
     */
    private JobPosting resolveJob(String jobId) {
        if (jobIdResolver.isPresent() && jobIdResolver.get().resolve(jobId).isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_JOB_ID);
        }
        return JobCatalog.find(jobId)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_JOB_ID));
    }
}
