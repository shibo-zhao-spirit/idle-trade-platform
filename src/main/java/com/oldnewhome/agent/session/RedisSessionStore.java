package com.oldnewhome.agent.session;
import com.fasterxml.jackson.databind.ObjectMapper;import org.springframework.context.annotation.Profile;import org.springframework.data.redis.core.StringRedisTemplate;import org.springframework.stereotype.Component;import java.time.Duration;
@Component @Profile("session-redis") public class RedisSessionStore {
 private final StringRedisTemplate redis;private final ObjectMapper mapper;
 public RedisSessionStore(StringRedisTemplate r,ObjectMapper m){redis=r;mapper=m;}
 public void put(Session s,long ttlSeconds){try{redis.opsForValue().set("agent:session:"+s.userId+":"+s.id,mapper.writeValueAsString(s.turns),Duration.ofSeconds(ttlSeconds));}catch(Exception e){throw new IllegalStateException("Session serialization failed",e);}}
 public String get(String userId,String id){return redis.opsForValue().get("agent:session:"+userId+":"+id);}
 public java.util.List<String> turns(String userId,String id){String value=get(userId,id);if(value==null)return null;try{return mapper.readValue(value,mapper.getTypeFactory().constructCollectionType(java.util.List.class,String.class));}catch(Exception e){throw new IllegalStateException("Session deserialization failed",e);}}
}
