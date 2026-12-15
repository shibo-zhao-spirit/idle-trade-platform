package com.oldnewhome.agent.session;
import java.time.Instant;
public record MessageRecord(long id,String role,String content,Object citations,Object toolResult,PendingActionData pendingAction,String pendingActionStatus,Instant createdAt) {}
