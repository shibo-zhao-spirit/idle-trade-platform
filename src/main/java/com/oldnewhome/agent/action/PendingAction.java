package com.oldnewhome.agent.action;
import java.time.Instant;import java.util.concurrent.atomic.AtomicBoolean;
public class PendingAction {
 public final String id,userId; public final long orderId; public final String summary; public final Instant expiresAt;
 public final AtomicBoolean used=new AtomicBoolean(false);
 public PendingAction(String id,String userId,long orderId,String summary,Instant expiresAt){this.id=id;this.userId=userId;this.orderId=orderId;this.summary=summary;this.expiresAt=expiresAt;}
}
