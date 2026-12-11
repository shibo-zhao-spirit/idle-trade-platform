package com.campus.trade.dto;
import jakarta.validation.constraints.*;
public record RegisterRequest(@NotBlank @Size(min=3,max=50) String username,@NotBlank @Size(min=8,max=72) String password,@NotBlank @Size(max=80) String nickname) {}
