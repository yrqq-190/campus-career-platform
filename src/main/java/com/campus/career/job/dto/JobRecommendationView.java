package com.campus.career.job.dto;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.util.List;

/**
 * 推荐列表成功响应的 {@code data}。
 *
 * <p>原先 {@code data} 直接是数组，导致 AC-2（画像无技能）与 AC-5（有技能但无匹配）
 * 都表现为 {@code []}，前端无法区分「先去补技能」和「暂无合适岗位」。
 * 改为对象后由 {@code skillMissing} 承载这一区别：
 * <ul>
 *   <li>{@code skillMissing = true}：画像没有技能标签，{@code items} 必为空（AC-2）；</li>
 *   <li>{@code skillMissing = false}：有技能但没命中任何岗位，{@code items} 为空（AC-5）；</li>
 *   <li>{@code skillMissing = false} 且 {@code items} 非空：正常推荐（AC-1）。</li>
 * </ul>
 *
 * @param items        推荐岗位列表，无匹配时为空数组而不是 null
 * @param skillMissing 画像是否缺少技能标签
 */
@JsonPropertyOrder({"items", "skillMissing"})
public record JobRecommendationView(List<JobRecommendationItem> items, boolean skillMissing) {

    public JobRecommendationView {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
