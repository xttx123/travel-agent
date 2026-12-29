package com.xt.travelagent;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

@Component
public class TravelPreviewTool {

    @Tool(name = "previewTravelBudget", returnDirect = true,
          description = "离线预估人民币旅行开销。departure、returnDate 为 yyyy-MM-dd，transportPerPersonCny 为每人往返，"
                  + "roomPerNightCny 为每间每晚，dailyPerPersonCny 为每人每天。仅 PREVIEW，可用 0 间房表示自理住宿。"
                  + "不可预订、付款或分享。")
    public TravelBudget.Estimate preview(TravelBudget.Plan plan) {
        return TravelBudget.preview(plan);
    }
}
