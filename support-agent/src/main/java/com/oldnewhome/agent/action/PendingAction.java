package com.oldnewhome.agent.action;
import java.time.Instant;import java.util.concurrent.atomic.AtomicBoolean;
public class PendingAction {
 public final String id,userId,type,summary; public final long orderId; public final java.util.Map<String,Object> payload; public final Instant expiresAt;
 public final AtomicBoolean used=new AtomicBoolean(false);
 public PendingAction(String id,String userId,long orderId,String summary,Instant expiresAt){this(id,userId,"cancel_order",orderId,summary,java.util.Map.of(),expiresAt);}
 public PendingAction(String id,String userId,String type,long orderId,String summary,java.util.Map<String,Object> payload,Instant expiresAt){this.id=id;this.userId=userId;this.type=type;this.orderId=orderId;this.summary=summary;this.payload=payload;this.expiresAt=expiresAt;}
}
