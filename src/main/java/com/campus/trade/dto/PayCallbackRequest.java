package com.campus.trade.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record PayCallbackRequest(@NotNull Long orderId, @NotBlank String paymentSerialNo, @NotNull @Positive BigDecimal amount) {}
