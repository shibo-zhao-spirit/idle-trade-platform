package com.oldnewhome.agent.session;
import java.time.Instant;
public record PendingActionData(String actionId,String summary,Instant expiresAt) {}
