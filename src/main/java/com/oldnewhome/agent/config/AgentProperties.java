package com.oldnewhome.agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "agent")
public record AgentProperties(String mode, String tradeBaseUrl, int inputMaxLength,
        int rateLimitPerMinute, int sessionTtlMinutes, int sessionMaxTurns,
        int actionTtlMinutes, int embeddingDimensions, String llmBaseUrl,
        String llmModel, String llmApiKey) { }
