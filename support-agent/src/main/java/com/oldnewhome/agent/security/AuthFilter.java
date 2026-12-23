package com.oldnewhome.agent.security;
import com.fasterxml.jackson.databind.JsonNode;import com.fasterxml.jackson.databind.ObjectMapper;import com.oldnewhome.agent.api.ApiEnvelope;import com.oldnewhome.agent.config.AgentProperties;
import jakarta.servlet.*;import jakarta.servlet.http.*;import org.springframework.stereotype.Component;import java.io.IOException;import java.nio.charset.StandardCharsets;import java.security.MessageDigest;import java.time.Instant;import java.util.Base64;import javax.crypto.Mac;import javax.crypto.spec.SecretKeySpec;
@Component public class AuthFilter extends GenericFilter {
 public static final String IDENTITY="identity"; private final ObjectMapper mapper; private final byte[] secret;
 public AuthFilter(ObjectMapper mapper,AgentProperties props){this.mapper=mapper;String s=props.jwtSecret();if(s==null||s.getBytes(StandardCharsets.UTF_8).length<32)throw new IllegalStateException("JWT_SECRET 至少需要 32 字节");this.secret=s.getBytes(StandardCharsets.UTF_8);}
 @Override public void doFilter(ServletRequest req,ServletResponse res,FilterChain chain)throws IOException,ServletException{
  HttpServletRequest r=(HttpServletRequest)req; HttpServletResponse w=(HttpServletResponse)res;
  if(!r.getRequestURI().startsWith("/api/")||r.getRequestURI().equals("/api/health")){chain.doFilter(req,res);return;}
  String auth=r.getHeader("Authorization");
  String user=auth!=null&&auth.startsWith("Bearer ")?verify(auth.substring(7).trim()):null;
  if(user==null){
   w.setStatus(401);w.setContentType("application/json");mapper.writeValue(w.getOutputStream(),ApiEnvelope.fail("UNAUTHORIZED","请先登录并提供交易平台 JWT"));return;
  }
  r.setAttribute(IDENTITY,new Identity(user,auth.substring(7).trim(),r.getRemoteAddr()));chain.doFilter(req,res);
 }
 private String verify(String token){
  try{
   String[] p=token.split("\\.",-1);if(p.length!=3)return null;
   JsonNode header=mapper.readTree(Base64.getUrlDecoder().decode(p[0]));
   String alg=switch(header.path("alg").asText()){case "HS256"->"HmacSHA256";case "HS384"->"HmacSHA384";case "HS512"->"HmacSHA512";default->null;};
   if(alg==null)return null;
   Mac mac=Mac.getInstance(alg);mac.init(new SecretKeySpec(secret,alg));
   byte[] expected=mac.doFinal((p[0]+"."+p[1]).getBytes(StandardCharsets.US_ASCII));
   byte[] actual=Base64.getUrlDecoder().decode(p[2]);
   if(!MessageDigest.isEqual(expected,actual))return null;
   JsonNode payload=mapper.readTree(Base64.getUrlDecoder().decode(p[1]));
   String sub=payload.path("sub").asText("");if(sub.isBlank())return null;
   Long.parseLong(sub);
   long exp=payload.path("exp").asLong(0);if(exp<=Instant.now().getEpochSecond())return null;
   return sub;
  }catch(Exception e){return null;}
 }
}
