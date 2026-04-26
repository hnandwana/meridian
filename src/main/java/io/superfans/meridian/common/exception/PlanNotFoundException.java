package io.superfans.meridian.common.exception;

import io.superfans.meridian.plan.PlanCode;
import org.springframework.http.HttpStatus;

public class PlanNotFoundException extends ApiException {
    public PlanNotFoundException(PlanCode code) {
        super(HttpStatus.BAD_REQUEST, "plan_not_found", "Unknown plan: " + code);
    }
}