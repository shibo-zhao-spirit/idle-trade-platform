package com.oldnewhome.agent.security;
import com.fasterxml.jackson.databind.ObjectMapper;import com.oldnewhome.agent.api.ApiEnvelope;
import jakarta.servlet.*;import jakarta.servlet.http.*;import org.springframework.stereotype.Component;import java.io.IOException;
@Component public class AuthFilter extends GenericFilter {
 public static final String IDENTITY="identity"; private final ObjectMapper mapper;
 public AuthFilter(ObjectMapper mapper){this.mapper=mapper;}
 @Override public void doFilter(ServletRequest req,ServletResponse res,FilterChain chain)throws IOException,ServletException{
  HttpServletRequest r=(HttpServletRequest)req; HttpServletResponse w=(HttpServletResponse)res;
  if(!r.getRequestURI().startsWith("/api/")||r.getRequestURI().equals("/api/health")){chain.doFilter(req,res);return;}
  String auth=r.getHeader("Authorization");
  if(auth==null||!auth.startsWith("Bearer ")||auth.substring(7).isBlank()){
   w.setStatus(401);w.setContentType("application/json");mapper.writeValue(w.getOutputStream(),ApiEnvelope.fail("UNAUTHORIZED","请先登录并提供交易平台 JWT"));return;
  }
  String token=auth.substring(7);String user="unknown";
  try{String[] p=token.split("\\.");if(p.length==3){var n=mapper.readTree(java.util.Base64.getUrlDecoder().decode(p[1]));if(n.has("sub"))user=n.get("sub").asText();}}catch(Exception ignored){}
  r.setAttribute(IDENTITY,new Identity(user,token,r.getRemoteAddr()));chain.doFilter(req,res);
 }
}
