package com.oldnewhome.agent.session;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.oldnewhome.agent.api.ApiException;
import org.springframework.stereotype.Component;
import org.springframework.http.HttpStatus;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class InMemorySessionStore implements SessionStore {
 private static class Row {String id,user,title="新会话",scene;Instant created,updated;final List<MessageRecord> messages=new ArrayList<>();Row(String i,String u,String sc,Instant n){id=i;user=u;scene=sc;created=updated=n;}}
 private final Map<String,Row> rows=new ConcurrentHashMap<>();private final AtomicLong seq=new AtomicLong();private final ObjectMapper mapper;
 public InMemorySessionStore(ObjectMapper mapper){this.mapper=mapper;}
 public void initialize(){} public boolean available(){return true;}
 public synchronized void create(String id,String userId,String scene,Instant now){rows.put(id,new Row(id,userId,scene,now));}
 public synchronized void create(String id,String userId,Instant now){create(id,userId,"support",now);}
 public boolean exists(String id,String userId){Row r=rows.get(id);return r!=null&&r.user.equals(userId);}
 public synchronized void append(String id,String userId,String scene,String user,String assistant,Object citations,Object tool,Object pending,String actionId,String status,Instant now,String title){Row r=rows.get(id);if(r==null){r=new Row(id,userId,scene,now);rows.put(id,r);}if(!r.user.equals(userId))throw notFound();boolean first=r.messages.stream().noneMatch(m->m.role().equals("user"));r.messages.add(new MessageRecord(seq.incrementAndGet(),"user",user,List.of(),null,null,null,now));r.messages.add(new MessageRecord(seq.incrementAndGet(),"assistant",assistant,citations==null?List.of():citations,tree(tool),pendingData(pending),status,now));if(first)r.title=title;r.updated=now;}
 public synchronized void append(String id,String userId,String user,String assistant,Object citations,Object tool,Object pending,String actionId,String status,Instant now,String title){append(id,userId,"support",user,assistant,citations,tool,pending,actionId,status,now,title);}
 public List<SessionSummary> list(String user,String scene){return rows.values().stream().filter(r->r.user.equals(user)&&(scene==null||scene.equals(r.scene))).sorted(Comparator.comparing((Row r)->r.updated).reversed().thenComparing((Row r)->r.created,Comparator.reverseOrder()).thenComparing((Row r)->r.id,Comparator.reverseOrder())).map(r->new SessionSummary(r.id,r.title,r.scene,r.created,r.updated,r.messages.size())).toList();}
 public List<SessionSummary> list(String user){return list(user,null);}
 public SessionDetail detail(String id,String user){Row r=rows.get(id);if(r==null||!r.user.equals(user))return null;return new SessionDetail(r.id,r.title,r.scene,r.created,r.updated,r.messages.size(),List.copyOf(r.messages));}
 public synchronized boolean delete(String id,String user){Row r=rows.get(id);return r!=null&&r.user.equals(user)&&rows.remove(id,r);}
 public synchronized void updatePendingStatus(String action,String status){rows.values().forEach(r->{for(int i=0;i<r.messages.size();i++){MessageRecord m=r.messages.get(i);if(m.pendingAction()!=null&&m.pendingAction().actionId().equals(action))r.messages.set(i,new MessageRecord(m.id(),m.role(),m.content(),m.citations(),m.toolResult(),m.pendingAction(),status,m.createdAt()));}});}
 private Object tree(Object o){return o==null?null:mapper.valueToTree(o);} private PendingActionData pendingData(Object o){if(o==null)return null;try{return mapper.convertValue(o,PendingActionData.class);}catch(Exception e){return null;}}
 private ApiException notFound(){return new ApiException("SESSION_NOT_FOUND","会话不存在或无权访问",HttpStatus.NOT_FOUND);}
}
