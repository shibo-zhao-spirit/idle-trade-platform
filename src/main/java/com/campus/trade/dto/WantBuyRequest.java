package com.campus.trade.dto;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
public record WantBuyRequest(@NotBlank @Size(max=80) String category,@NotBlank @Size(max=500) String keywords,@NotNull @DecimalMin("0.01") @Digits(integer=10,fraction=2) BigDecimal budget) {}
