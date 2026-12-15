package com.oldnewhome.agent.agent;
import java.util.*;
public record ChatResponse(String sessionId,String scene,String reply,boolean mock,List<Citation> citations,Object toolResult,Object pendingAction,Map<String,Object> usage) {
 public record Citation(String document,String title,String excerpt){}
}
