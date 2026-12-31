package com.hms.fee.service;

import com.hms.fee.dto.CreateFeePlanRequest;
import com.hms.fee.dto.FeePlanResponse;
import com.hms.fee.dto.UpdateFeePlanRequest;
import com.hms.fee.entity.FeePlan;
import com.hms.fee.repository.FeePlanRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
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
        plan.setBasePrice(request.basePrice());
        plan.setDiscountPercent(request.discountPercent());
        plan.setDescription(request.description() != null ? request.description().trim() : null);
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
        if (request.basePrice() != null) {
            plan.setBasePrice(request.basePrice());
        }
        if (request.discountPercent() != null) {
            plan.setDiscountPercent(request.discountPercent());
        }
        if (request.description() != null) {
            plan.setDescription(request.description().trim());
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
        BigDecimal base = plan.getBasePrice();
        BigDecimal discountPct = plan.getDiscountPercent() != null ? plan.getDiscountPercent() : BigDecimal.ZERO;
        BigDecimal discountAmt = BigDecimal.ZERO;
        BigDecimal finalPrice = null;
        if (base != null && base.compareTo(BigDecimal.ZERO) > 0) {
            discountAmt = base.multiply(discountPct).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
            finalPrice = base.subtract(discountAmt).setScale(2, RoundingMode.HALF_UP);
        }
        return new FeePlanResponse(
            plan.getId(),
            plan.getName(),
            plan.getDuration(),
            plan.getDurationMonths(),
            base,
            discountPct,
            discountAmt,
            finalPrice,
            plan.getDescription(),
            plan.isActive(),
            plan.getCreatedAt()
        );
    }
}
