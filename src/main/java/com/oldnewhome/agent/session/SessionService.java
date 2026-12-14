package com.oldnewhome.agent.session;
import com.oldnewhome.agent.api.ApiException;import com.oldnewhome.agent.config.AgentProperties;import com.oldnewhome.agent.security.Identity;import org.springframework.http.HttpStatus;import org.springframework.stereotype.Service;import java.time.Instant;import java.util.*;import java.util.concurrent.ConcurrentHashMap;
@Service public class SessionService {
 private final Map<String,Session> sessions=new ConcurrentHashMap<>();private final AgentProperties p;private final RedisSessionStore redis;
 public SessionService(AgentProperties p,org.springframework.beans.factory.ObjectProvider<RedisSessionStore> redis){this.p=p;this.redis=redis.getIfAvailable();}
 public Session get(String id,Identity who){if(id==null||id.isBlank())return new Session(UUID.randomUUID().toString(),who.userId());Session s=sessions.get(id);
  if(s==null&&redis!=null){var turns=redis.turns(who.userId(),id);if(turns!=null){s=new Session(id,who.userId());s.turns.addAll(turns);sessions.put(id,s);}}
  if(s==null||!s.userId.equals(who.userId())||s.touched.plusSeconds(p.sessionTtlMinutes()*60L).isBefore(Instant.now()))throw new ApiException("SESSION_NOT_FOUND","会话不存在或无权访问",HttpStatus.NOT_FOUND);return s;}
 public void save(Session s,String user,String assistant){s.turns.addLast("用户："+user);s.turns.addLast("客服："+assistant);while(s.turns.size()>p.sessionMaxTurns()*2)s.turns.removeFirst();s.touched=Instant.now();sessions.put(s.id,s);if(redis!=null)redis.put(s,p.sessionTtlMinutes()*60L);}
}
