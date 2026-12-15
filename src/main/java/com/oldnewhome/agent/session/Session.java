package com.oldnewhome.agent.session;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;

public class Session {
 public final String id,userId; public final Deque<String> turns=new ArrayDeque<>(); public Instant touched=Instant.now();
 public Session(String id,String userId){this.id=id;this.userId=userId;}
}
