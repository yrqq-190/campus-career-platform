package com.campus.career.job.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.util.List;

/**
 * 推荐列表成功响应的 {@code data}。
 *
 * <p>原先 {@code data} 直接是数组，导致 AC-2（画像无技能）与 AC-5（有技能但无匹配）
 * 都表现为 {@code []}，前端无法区分「先去补技能」和「暂无合适岗位」。
 * 改为对象后用 {@code status} 承载降级状态（与贾小舒的契约口径一致）：
 * <ul>
 *   <li>{@code status = "PROFILE_SKILL_MISSING"}：画像没有技能标签，{@code items} 必为空（AC-2）；</li>
 *   <li>{@code status} 不出现（null 不序列化）：有技能但没命中任何岗位，{@code items} 为空（AC-5）；</li>
 *   <li>{@code status} 不出现且 {@code items} 非空：正常推荐（AC-1）。</li>
 * </ul>
 *
 * @param items  推荐岗位列表，无匹配时为空数组而不是 null
 * @param status 降级状态，无技能时为 {@code PROFILE_SKILL_MISSING}，否则为 null
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonPropertyOrder({"items", "status"})
public record JobRecommendationView(List<JobRecommendationItem> items, String status) {

    /** 画像缺少技能标签时的降级状态值。 */
    public static final String PROFILE_SKILL_MISSING = "PROFILE_SKILL_MISSING";

    public JobRecommendationView {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
