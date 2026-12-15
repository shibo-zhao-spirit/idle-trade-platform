package com.oldnewhome.agent.session;

import java.time.Instant;
import java.util.List;

public interface SessionStore {
 void initialize();
 boolean available();
 void create(String id,String userId,String scene,Instant now);
 boolean exists(String id,String userId);
 void append(String id,String userId,String scene,String user,String assistant,Object citations,Object toolResult,Object pendingAction,String pendingActionId,String pendingActionStatus,Instant now,String title);
 List<SessionSummary> list(String userId,String scene);
 SessionDetail detail(String id,String userId);
 boolean delete(String id,String userId);
 void updatePendingStatus(String actionId,String status);
}
