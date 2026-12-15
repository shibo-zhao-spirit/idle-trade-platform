package com.oldnewhome.agent.session;

import com.fasterxml.jackson.databind.JsonNode;
import com.oldnewhome.agent.api.ApiException;
import com.oldnewhome.agent.config.AgentProperties;
import com.oldnewhome.agent.security.Identity;
import org.slf4j.Logger;import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;import org.springframework.boot.ApplicationArguments;import org.springframework.boot.ApplicationRunner;import org.springframework.http.HttpStatus;import org.springframework.stereotype.Service;
import java.time.Instant;import java.util.*;

@Service
public class SessionService implements ApplicationRunner {
 private static final Logger log=LoggerFactory.getLogger(SessionService.class);private final SessionStore jdbc,memory;private final AgentProperties props;private final String configured;private SessionStore active;
 public SessionService(JdbcSessionStore jdbc,InMemorySessionStore memory,AgentProperties props,@Value("${agent.session-store:auto}") String configured){this.jdbc=jdbc;this.memory=memory;this.props=props;this.configured=configured;}
 public void run(ApplicationArguments args){String mode=configured.toLowerCase(Locale.ROOT);if("memory".equals(mode)){active=memory;return;}if(!Set.of("auto","jdbc").contains(mode))throw new IllegalStateException("agent.session-store must be auto, jdbc, or memory");try{jdbc.initialize();active=jdbc;}catch(Exception e){if("jdbc".equals(mode))throw new IllegalStateException("JDBC session store initialization failed",e);log.warn("JDBC session store unavailable; falling back to memory",e);active=memory;}}
 public String storeType(){return store()==jdbc?"jdbc":"memory";}private SessionStore store(){if(active==null){if("memory".equalsIgnoreCase(configured))active=memory;else{try{jdbc.initialize();active=jdbc;}catch(Exception e){if("jdbc".equalsIgnoreCase(configured))throw new IllegalStateException("JDBC session store initialization failed",e);log.warn("JDBC session store unavailable; falling back to memory",e);active=memory;}}}return active;}
 public Session newSession(Identity who){return new Session(UUID.randomUUID().toString(),who.userId());}
 public Session get(String id,Identity who){if(id==null||id.isBlank())return newSession(who);if(!store().exists(id,who.userId()))throw notFound();Session s=new Session(id,who.userId());SessionDetail d=store().detail(id,who.userId());if(d!=null){List<MessageRecord> ms=d.messages();int start=Math.max(0,ms.size()-props.sessionMaxTurns()*2);for(int i=start;i<ms.size();i++){MessageRecord m=ms.get(i);s.turns.addLast(("user".equals(m.role())?"用户：":"客服：")+m.content());}}return s;}
 public SessionSummary create(Identity who){Session s=newSession(who);store().create(s.id,who.userId(),Instant.now());return store().list(who.userId()).stream().filter(x->x.id().equals(s.id)).findFirst().orElseThrow(this::notFound);}
 public void save(Session s,String user,String assistant){save(s,user,assistant,List.of(),null,null,null,null);}
 public void save(Session s,String user,String assistant,Object citations,Object tool,Object pending,String actionId,String status){Instant now=Instant.now();String title=truncate(user);store().append(s.id,s.userId,user,assistant,citations,tool,pending,actionId,status,now,title);s.turns.addLast("用户："+user);s.turns.addLast("客服："+assistant);while(s.turns.size()>props.sessionMaxTurns()*2)s.turns.removeFirst();s.touched=now;}
 public List<SessionSummary> list(Identity who){return store().list(who.userId());}public SessionDetail detail(String id,Identity who){SessionDetail d=store().detail(id,who.userId());if(d==null)throw notFound();List<MessageRecord> ms=d.messages().stream().map(m->{String status=m.pendingActionStatus();if(m.pendingAction()!=null&&"PENDING".equals(status)&&m.pendingAction().expiresAt().isBefore(Instant.now()))status="EXPIRED";return new MessageRecord(m.id(),m.role(),m.content(),m.citations()==null?List.of():m.citations(),m.toolResult(),m.pendingAction(),status,m.createdAt());}).toList();return new SessionDetail(d.id(),d.title(),d.createdAt(),d.updatedAt(),d.messageCount(),ms);}
 public boolean delete(String id,Identity who){if(!store().delete(id,who.userId()))throw notFound();return true;}public void updatePendingStatus(String id,String status){store().updatePendingStatus(id,status);}
 private String truncate(String s){return s.length()>30?s.substring(0,30)+"…":s;}private ApiException notFound(){return new ApiException("SESSION_NOT_FOUND","会话不存在或无权访问",HttpStatus.NOT_FOUND);}
}
