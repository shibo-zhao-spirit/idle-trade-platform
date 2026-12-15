package com.oldnewhome.agent.api;
import com.oldnewhome.agent.action.ActionService;import com.oldnewhome.agent.agent.*;import com.oldnewhome.agent.config.AgentProperties;import com.oldnewhome.agent.rag.RagService;import com.oldnewhome.agent.security.*;import com.oldnewhome.agent.usage.UsageService;import com.oldnewhome.agent.session.SessionService;
import jakarta.servlet.http.HttpServletRequest;import jakarta.validation.Valid;import org.springframework.http.*;import org.springframework.web.bind.annotation.*;import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;import java.io.IOException;import java.util.*;import java.util.concurrent.*;
@RestController @RequestMapping("/api") public class ChatController {
 private final ChatService chat;private final ActionService actions;private final RagService rag;private final AgentProperties props;private final UsageService usage;private final SessionService sessions;
 public ChatController(ChatService c,ActionService a,RagService r,AgentProperties p,UsageService u,SessionService s){chat=c;actions=a;rag=r;props=p;usage=u;sessions=s;}
 private Identity id(HttpServletRequest r){return (Identity)r.getAttribute(AuthFilter.IDENTITY);}
 @PostMapping("/chat") public ApiEnvelope<ChatResponse> chat(@Valid @RequestBody ChatRequest b,HttpServletRequest r){return ApiEnvelope.ok(chat.chat(b,id(r)));}
 @PostMapping(value="/chat/stream",produces=MediaType.TEXT_EVENT_STREAM_VALUE) public SseEmitter stream(@Valid @RequestBody ChatRequest b,HttpServletRequest r){SseEmitter e=new SseEmitter(30000L);try{
  ChatResponse x=chat.chat(b,id(r));String[] words=x.reply().split("(?<=\\s)|(?<=。)|(?<=，)");for(String w:words)e.send(SseEmitter.event().name("delta").data(Map.of("text",w)));
  e.send(SseEmitter.event().name("citations").data(Map.of("citations",x.citations())));if(x.toolResult()!=null)e.send(SseEmitter.event().name("tool_result").data(Map.of("result",x.toolResult())));if(x.pendingAction()!=null)e.send(SseEmitter.event().name("pending_action").data(x.pendingAction()));e.send(SseEmitter.event().name("done").data(x));e.complete();
 }catch(Exception ex){try{e.send(SseEmitter.event().name("error").data(Map.of("error",ex instanceof ApiException a?a.code():"INTERNAL_ERROR","message",ex.getMessage()==null?"请求失败":ex.getMessage())));}catch(IOException ignored){}e.complete();}return e;}
 @PostMapping("/actions/{actionId}/confirm") public ApiEnvelope<Object> confirm(@PathVariable String actionId,HttpServletRequest r){return ApiEnvelope.ok(actions.confirm(actionId,id(r)));}
 @GetMapping("/health") public ApiEnvelope<Map<String,Object>> health(){return ApiEnvelope.ok(Map.of("status","UP","mode",("mock".equalsIgnoreCase(props.mode())||props.llmApiKey().isBlank())?"mock":"real","vectorStore",rag.storeType(),"sessionStore",sessions.storeType(),"knowledgeChunks",rag.count()));}
 @GetMapping("/admin/usage") public ApiEnvelope<Map<String,Object>> usage(){return ApiEnvelope.ok(usage.snapshot());}
}
