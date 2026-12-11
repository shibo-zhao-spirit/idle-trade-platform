package com.campus.trade.dto;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
public record BargainRequest(@NotNull Long productId,@NotNull @DecimalMin("0.01") @Digits(integer=10,fraction=2) BigDecimal offerPrice) {}
