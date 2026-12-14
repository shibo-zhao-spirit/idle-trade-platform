package com.oldnewhome.agent.config;
import com.fasterxml.jackson.databind.ObjectMapper;import com.oldnewhome.agent.api.ApiEnvelope;import com.oldnewhome.agent.security.AuthFilter;import com.oldnewhome.agent.security.Identity;
import jakarta.servlet.*;import jakarta.servlet.http.*;import org.springframework.stereotype.Component;import java.io.IOException;import java.util.concurrent.*;
@Component public class RateLimitFilter extends GenericFilter {
 private record Window(long start,int count){} private final ConcurrentHashMap<String,Window> windows=new ConcurrentHashMap<>();private final AgentProperties p;private final ObjectMapper mapper;
 public RateLimitFilter(AgentProperties p,ObjectMapper m){this.p=p;mapper=m;}
 public void doFilter(ServletRequest req,ServletResponse res,FilterChain chain)throws IOException,ServletException{
  HttpServletRequest r=(HttpServletRequest)req;HttpServletResponse w=(HttpServletResponse)res;if(!r.getRequestURI().startsWith("/api/chat")){chain.doFilter(req,res);return;}
  Identity i=(Identity)r.getAttribute(AuthFilter.IDENTITY);String key=i==null?r.getRemoteAddr():i.userId();long now=System.currentTimeMillis();final boolean[] limited={false};
  windows.compute(key,(k,v)->{if(v==null||now-v.start()>=60000)return new Window(now,1);if(v.count()>=p.rateLimitPerMinute()){limited[0]=true;return v;}return new Window(v.start(),v.count()+1);});
  if(limited[0]){w.setStatus(429);w.setContentType("application/json");mapper.writeValue(w.getOutputStream(),ApiEnvelope.fail("RATE_LIMITED","请求过于频繁，请稍后再试"));return;}chain.doFilter(req,res);
 }
}
