package com.aadi.event_registration.registration.dto;

import com.aadi.event_registration.registration.entity.RefundStatus;

import java.math.BigDecimal;
import java.util.List;

public record CancelRegistrationResponse(Long registrationId, String status, BigDecimal refundAmount,
                                         RefundStatus refundStatus, List<Long> promoted) {}
