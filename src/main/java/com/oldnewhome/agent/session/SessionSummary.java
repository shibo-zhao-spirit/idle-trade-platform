package com.oldnewhome.agent.session;
import java.time.Instant;
public record SessionSummary(String id,String title,String scene,Instant createdAt,Instant updatedAt,long messageCount) {
 public SessionSummary(String id,String title,Instant createdAt,Instant updatedAt,long messageCount){this(id,title,"support",createdAt,updatedAt,messageCount);}
}
