package com.oldnewhome.agent.session;
import java.time.Instant;
public record SessionSummary(String id,String title,Instant createdAt,Instant updatedAt,long messageCount) {}
