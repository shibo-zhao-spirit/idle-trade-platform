package com.oldnewhome.agent.session;
import java.time.Instant;
import java.util.List;
public record SessionDetail(String id,String title,String scene,Instant createdAt,Instant updatedAt,long messageCount,List<MessageRecord> messages) {
 public SessionDetail(String id,String title,Instant createdAt,Instant updatedAt,long messageCount,List<MessageRecord> messages){this(id,title,"support",createdAt,updatedAt,messageCount,messages);}
}
