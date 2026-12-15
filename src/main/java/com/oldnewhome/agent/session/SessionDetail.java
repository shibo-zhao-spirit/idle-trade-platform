package com.oldnewhome.agent.session;
import java.time.Instant;
import java.util.List;
public record SessionDetail(String id,String title,Instant createdAt,Instant updatedAt,long messageCount,List<MessageRecord> messages) {}
