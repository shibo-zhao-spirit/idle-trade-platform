package com.oldnewhome.agent;
import com.fasterxml.jackson.databind.ObjectMapper;import com.oldnewhome.agent.config.AgentProperties;import com.oldnewhome.agent.security.AuthFilter;import com.oldnewhome.agent.security.Identity;
import jakarta.servlet.FilterChain;import org.junit.jupiter.api.Test;import org.springframework.mock.web.MockHttpServletRequest;import org.springframework.mock.web.MockHttpServletResponse;
import java.nio.charset.StandardCharsets;import java.time.Instant;import java.util.Base64;import java.util.concurrent.atomic.AtomicBoolean;import javax.crypto.Mac;import javax.crypto.spec.SecretKeySpec;
import static org.junit.jupiter.api.Assertions.*;
class AuthFilterTests {
 static final String SECRET="test-secret-key-at-least-32-bytes-long!!";
 AuthFilter filter(){return new AuthFilter(new ObjectMapper(),new AgentProperties("mock","",2000,100,12,5,256,"","model","",SECRET));}
 String b64(String s){return Base64.getUrlEncoder().withoutPadding().encodeToString(s.getBytes(StandardCharsets.UTF_8));}
 String token(String sub,long exp)throws Exception{
  String h=b64("{\"alg\":\"HS384\",\"typ\":\"JWT\"}"),p=b64("{\"sub\":\""+sub+"\",\"exp\":"+exp+"}");
  Mac mac=Mac.getInstance("HmacSHA384");mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8),"HmacSHA384"));
  String sig=Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal((h+"."+p).getBytes(StandardCharsets.US_ASCII)));
  return h+"."+p+"."+sig;
 }
 record Result(int status,boolean chained,Object identity){}
 Result run(String auth)throws Exception{
  MockHttpServletRequest req=new MockHttpServletRequest("POST","/api/chat");req.setRequestURI("/api/chat");
  if(auth!=null)req.addHeader("Authorization",auth);
  MockHttpServletResponse res=new MockHttpServletResponse();AtomicBoolean chained=new AtomicBoolean();
  FilterChain chain=(q,s)->chained.set(true);
  filter().doFilter(req,res,chain);
  return new Result(res.getStatus(),chained.get(),req.getAttribute(AuthFilter.IDENTITY));
 }
 @Test void validTokenPasses()throws Exception{
  Result r=run("Bearer "+token("42",Instant.now().getEpochSecond()+3600));
  assertTrue(r.chained());assertEquals("42",((Identity)r.identity()).userId());
 }
 @Test void forgedPayloadRejected()throws Exception{
  String[] p=token("42",Instant.now().getEpochSecond()+3600).split("\\.");
  String forged=p[0]+"."+b64("{\"sub\":\"999\",\"exp\":"+(Instant.now().getEpochSecond()+3600)+"}")+"."+p[2];
  Result r=run("Bearer "+forged);assertEquals(401,r.status());assertFalse(r.chained());
 }
 @Test void expiredTokenRejected()throws Exception{
  Result r=run("Bearer "+token("42",Instant.now().getEpochSecond()-60));
  assertEquals(401,r.status());assertFalse(r.chained());
 }
 @Test void missingTokenRejected()throws Exception{
  Result r=run(null);assertEquals(401,r.status());assertFalse(r.chained());
 }
}
