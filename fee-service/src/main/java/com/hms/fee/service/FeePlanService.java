package com.hms.fee.service;

import com.hms.fee.dto.CreateFeePlanRequest;
import com.hms.fee.dto.FeePlanResponse;
import com.hms.fee.dto.UpdateFeePlanRequest;
import com.hms.fee.entity.FeePlan;
import com.hms.fee.repository.FeePlanRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class FeePlanService {

    private final FeePlanRepository feePlanRepository;

    public FeePlanService(FeePlanRepository feePlanRepository) {
        this.feePlanRepository = feePlanRepository;
    }

    @Transactional
    public FeePlanResponse createPlan(CreateFeePlanRequest request) {
        String trimmedName = request.name().trim();
        if (feePlanRepository.existsByNameIgnoreCase(trimmedName)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Plan with this name already exists");
        }

        FeePlan plan = new FeePlan();
        plan.setName(trimmedName);
        plan.setDuration(request.duration());
        plan.setDiscountPercent(request.discountPercent());
        plan.setDescription(request.description());
        plan.setActive(true);

        return toResponse(feePlanRepository.save(plan));
    }

    @Transactional
    public FeePlanResponse updatePlan(Long planId, UpdateFeePlanRequest request) {
        FeePlan plan = feePlanRepository.findById(planId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Fee plan not found"));

        if (request.name() != null && !request.name().isBlank()) {
            String trimmedName = request.name().trim();
            if (!trimmedName.equalsIgnoreCase(plan.getName()) && feePlanRepository.existsByNameIgnoreCase(trimmedName)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Plan with this name already exists");
            }
            plan.setName(trimmedName);
        }
        if (request.discountPercent() != null) {
            plan.setDiscountPercent(request.discountPercent());
        }
        if (request.description() != null) {
            plan.setDescription(request.description());
        }
        if (request.active() != null) {
            plan.setActive(request.active());
        }

        return toResponse(feePlanRepository.save(plan));
    }

    @Transactional(readOnly = true)
    public List<FeePlanResponse> listPlans(boolean includeInactive) {
        List<FeePlan> plans = includeInactive
            ? feePlanRepository.findAllByOrderByDurationMonthsAsc()
            : feePlanRepository.findByActiveTrueOrderByDurationMonthsAsc();
        return plans.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public FeePlan getActivePlanOrThrow(Long planId) {
        FeePlan plan = feePlanRepository.findById(planId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Fee plan not found"));
        if (!plan.isActive()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Selected fee plan is no longer active");
        }
        return plan;
    }

    private FeePlanResponse toResponse(FeePlan plan) {
        return new FeePlanResponse(
            plan.getId(),
            plan.getName(),
            plan.getDuration(),
            plan.getDurationMonths(),
            plan.getDiscountPercent(),
            plan.getDescription(),
            plan.isActive(),
            plan.getCreatedAt()
        );
    }
}
