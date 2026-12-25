package com.campus.career.reminder;

import com.campus.career.common.BusinessException;
import com.campus.career.common.ErrorCode;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * M6 面试登记与提醒规则业务层（T18a 规则 + T18b 落库），对应 MVP2-M6-1 与改期/取消。
 *
 * <p>人工边界（mvp2-task-boundaries 边界 2）：幂等键固定 {@code (interviewId, nodeType)}，
 * 重试上限 3，改期/取消旧提醒置 CANCELLED。本类只在该边界内实现，不引入第二种幂等键。
 *
 * <p>判定顺序：
 * <ul>
 *   <li>登记：startTime 缺失/早于当前 → 400 不写库；保存面试 → 按五节点生成提醒（唯一键拦截）。</li>
 *   <li>改期：记录不存在/非本人 404 → 已取消再改 409 → 新时间早于当前 400 → 逐节点 UPDATE，
 *       未过期复位 PENDING、已过期置 CANCELLED，不删除不重插。</li>
 *   <li>取消：404 → 已取消再操作 409 → 五节点全置 CANCELLED。</li>
 * </ul>
 */
@Service
public class InterviewService {

    private final InterviewRepository interviewRepository;
    private final ReminderRepository reminderRepository;

    public InterviewService(InterviewRepository interviewRepository,
                            ReminderRepository reminderRepository) {
        this.interviewRepository = interviewRepository;
        this.reminderRepository = reminderRepository;
    }

    /** 登记结果：面试主体 + 生成的 5 条提醒。 */
    public record RegistrationResult(Interview interview, List<Reminder> reminders) {
    }

    /** 改期结果：面试主体 + 仍有效的未来提醒 + 已过期被跳过的节点。 */
    public record RescheduleResult(Interview interview,
                                   List<Reminder> activeReminders,
                                   List<ReminderNodeType> skippedExpiredNodes) {
    }

    /**
     * 登记面试并生成 5 条提醒（MVP2-M6-1）。
     *
     * @throws BusinessException startTime 缺失或早于当前 → 400 INVALID_ARGUMENT，不写库
     */
    @Transactional
    public RegistrationResult register(String studentId,
                                       String company,
                                       String position,
                                       OffsetDateTime startTime,
                                       OffsetDateTime departureTime,
                                       String location,
                                       String format) {
        return reminderRepository.inEdit(() -> {
            OffsetDateTime now = OffsetDateTime.now();
            if (startTime == null || !startTime.isAfter(now)) {
                throw new BusinessException(ErrorCode.INVALID_ARGUMENT, "startTime 必须晚于当前时间");
            }

            boolean baselineFallback = departureTime == null;
            Interview interview = interviewRepository.save(new Interview(
                    null, studentId, company, position, location, format,
                    startTime, departureTime, InterviewStatus.SCHEDULED,
                    baselineFallback, now, now));
            String interviewId = interview.interviewId();
            for (ReminderNodeType node : ReminderNodeType.values()) {
                reminderRepository.insertIfAbsent(new Reminder(
                        null, interviewId, node, node.triggerAt(startTime, departureTime),
                        null, ReminderStatus.PENDING, 0, null, now));
            }
            return new RegistrationResult(interview, reminderRepository.findByInterview(interviewId));
        });
    }

    /**
     * 改期：按 (interviewId, nodeType) UPDATE 覆盖同一行，未过期节点复位 PENDING，
     * 已过期节点置 CANCELLED；面试状态置 RESCHEDULED。不删除不重插。
     *
     * @throws BusinessException 记录不存在/非本人 404；已取消再改 409；新 startTime 非法 400
     */
    @Transactional
    public RescheduleResult reschedule(String studentId,
                                       String interviewId,
                                       OffsetDateTime newStartTime,
                                       OffsetDateTime newDepartureTime) {
        return reminderRepository.inEdit(() -> {
            Interview interview = requireOwnedInterviewForUpdate(studentId, interviewId);
            if (interview.status() == InterviewStatus.CANCELLED || interview.status() == InterviewStatus.ARCHIVED) {
                throw new BusinessException(ErrorCode.INVALID_STATUS_TRANSITION);
            }
            OffsetDateTime now = OffsetDateTime.now();
            if (newStartTime == null || !newStartTime.isAfter(now)) {
                throw new BusinessException(ErrorCode.INVALID_ARGUMENT, "改期后的 startTime 必须晚于当前时间");
            }

            List<Reminder> active = new ArrayList<>();
            List<ReminderNodeType> skipped = new ArrayList<>();
            for (ReminderNodeType node : ReminderNodeType.values()) {
                Reminder existing = reminderRepository
                        .findNodeForUpdate(interviewId, node)
                        .orElseThrow(() -> new BusinessException(ErrorCode.SCORE_NOT_TRACEABLE));
                OffsetDateTime newRemindAt = node.triggerAt(newStartTime, newDepartureTime);
                if (!newRemindAt.isAfter(now) && existing.status() == ReminderStatus.SENT) {
                    // A previously sent node remains historical evidence when the new time is also past.
                    skipped.add(node);
                    continue;
                }
                if (!newRemindAt.isAfter(now)) {
                    // 已过期未发送节点：置 CANCELLED，扫描跳过
                    Reminder cancelled = new Reminder(
                            existing.reminderId(), interviewId, node, newRemindAt,
                            existing.sentAt(), ReminderStatus.CANCELLED,
                            existing.retryCount(), existing.failReason(), existing.createdAt());
                    reminderRepository.save(cancelled);
                    skipped.add(node);
                } else {
                    // 未过期节点：UPDATE 覆盖同一行，复位 PENDING、重试归零、清空发送/失败字段
                    Reminder reset = new Reminder(
                            existing.reminderId(), interviewId, node, newRemindAt,
                            null, ReminderStatus.PENDING, 0, null, existing.createdAt());
                    reminderRepository.save(reset);
                    active.add(reset);
                }
            }

            Interview updated = new Interview(
                    interview.interviewId(), studentId, interview.company(), interview.position(),
                    interview.location(), interview.format(), newStartTime, newDepartureTime,
                    InterviewStatus.RESCHEDULED, newDepartureTime == null, interview.createdAt(), now);
            return new RescheduleResult(interviewRepository.save(updated), List.copyOf(active), List.copyOf(skipped));
        });
    }

    /**
     * 取消面试：五节点全置 CANCELLED，面试状态置 CANCELLED。
     *
     * @throws BusinessException 记录不存在/非本人 404；已取消再操作 409
     */
    @Transactional
    public Interview cancel(String studentId, String interviewId) {
        return reminderRepository.inEdit(() -> {
            Interview interview = requireOwnedInterviewForUpdate(studentId, interviewId);
            if (interview.status() == InterviewStatus.CANCELLED || interview.status() == InterviewStatus.ARCHIVED) {
                throw new BusinessException(ErrorCode.INVALID_STATUS_TRANSITION);
            }
            OffsetDateTime now = OffsetDateTime.now();
            for (ReminderNodeType node : ReminderNodeType.values()) {
                Reminder existing = reminderRepository
                        .findNodeForUpdate(interviewId, node)
                        .orElseThrow(() -> new BusinessException(ErrorCode.SCORE_NOT_TRACEABLE));
                Reminder cancelled = new Reminder(
                        existing.reminderId(), interviewId, node, existing.remindAt(),
                        existing.sentAt(), ReminderStatus.CANCELLED,
                        existing.retryCount(), existing.failReason(), existing.createdAt());
                reminderRepository.save(cancelled);
            }
            Interview cancelledInterview = new Interview(
                    interview.interviewId(), studentId, interview.company(), interview.position(),
                    interview.location(), interview.format(), interview.startTime(),
                    interview.departureTime(), InterviewStatus.CANCELLED,
                    interview.baselineFallback(), interview.createdAt(), now);
            return interviewRepository.save(cancelledInterview);
        });
    }

    /** 取本人面试；不存在或非本人统一 404，不暴露存在性。 */
    public Interview requireOwnedInterview(String studentId, String interviewId) {
        return interviewRepository.findById(interviewId)
                .filter(saved -> saved.studentId().equals(studentId))
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    private Interview requireOwnedInterviewForUpdate(String studentId, String interviewId) {
        return interviewRepository.findByIdForUpdate(interviewId)
                .filter(saved -> saved.studentId().equals(studentId))
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }
}
