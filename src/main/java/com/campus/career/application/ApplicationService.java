package com.campus.career.application;

import com.campus.career.common.BusinessException;
import com.campus.career.common.ErrorCode;
import com.campus.career.job.JobCatalog;
import com.campus.career.job.JobPosting;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;

/**
 * M4 投递登记业务层（T14 成功路径，MVP2-M4-1）。
 *
 * <p>判定顺序固定为「jobId 缺失 → jobId 无法解析 → 写库」，前两步不过都不写库。
 * 重复登记与非法流转由 T15 接入；本层不做自动判定投递（点外链不算投递）。
 */
@Service
public class ApplicationService {

    private final ApplicationRepository repository;

    public ApplicationService(ApplicationRepository repository) {
        this.repository = repository;
    }

    /**
     * 登记投递（成功路径）。
     *
     * @throws BusinessException jobId 缺失 / status 非 APPLIED → 400 INVALID_ARGUMENT；
     *                           jobId 无法解析 → 400 INVALID_JOB_ID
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
        repository.save(application);
        return application;
    }

    /**
     * 内存 profile：按 {@link JobCatalog} 解析 jobId；解析失败返 400 INVALID_JOB_ID（不是 404）。
     * 落库 profile 的 jobId→job.id 映射由 T16 的 JobIdResolver 接管，服务层调用点不变。
     */
    private JobPosting resolveJob(String jobId) {
        return JobCatalog.find(jobId)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_JOB_ID));
    }
}
