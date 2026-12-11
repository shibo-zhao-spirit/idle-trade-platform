package com.campus.trade.dto;
public record AuthResponse(String token, long userId, String username, String nickname) {}
