package com.xt.travelagent;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class TravelPreviewController {

    @PostMapping("/api/travel/preview")
    TravelBudget.Estimate preview(@RequestBody TravelBudget.Plan plan) {
        return TravelBudget.preview(plan);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail invalidPlan(IllegalArgumentException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ProblemDetail invalidBody() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "请检查 JSON 字段、类型和请求动作");
    }
}
