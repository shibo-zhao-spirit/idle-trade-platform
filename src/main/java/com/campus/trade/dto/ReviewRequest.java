package com.campus.trade.dto;
import jakarta.validation.constraints.*;
public record ReviewRequest(@NotNull @Min(1) @Max(5) Integer score,@Size(max=1000) String content) {}
