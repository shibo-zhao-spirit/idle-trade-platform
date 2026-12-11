package com.campus.trade.dto;
import jakarta.validation.constraints.*; import java.math.BigDecimal;
public record ProductRequest(@NotBlank @Size(max=80) String category,@NotBlank @Size(max=150) String title,@NotBlank String description,@NotNull @DecimalMin(value="0.01") @Digits(integer=10,fraction=2) BigDecimal price,@NotNull @Min(0) @Max(100000) Integer stock) {}
