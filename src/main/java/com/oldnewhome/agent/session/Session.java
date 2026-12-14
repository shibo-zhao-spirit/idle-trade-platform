package com.oldnewhome.agent.session;
import java.time.Instant;import java.util.*;
public class Session {public final String id,userId;public final Deque<String> turns=new ArrayDeque<>();public Instant touched=Instant.now();public Session(String i,String u){id=i;userId=u;}}
