package io.superfans.meridian.validation;

import io.superfans.meridian.plan.PlanCode;
import io.superfans.meridian.plan.PlanRepository;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ValidPlanValidator implements ConstraintValidator<ValidPlan, PlanCode> {

    private final PlanRepository planRepository;

    @Override
    public boolean isValid(PlanCode value, ConstraintValidatorContext context) {
        if (value == null) return true;
        return planRepository.findByCode(value).isPresent();
    }
}