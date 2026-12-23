package com.oldnewhome.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.oldnewhome.agent.action.ActionService;
import com.oldnewhome.agent.agent.*;
import com.oldnewhome.agent.config.AgentProperties;
import com.oldnewhome.agent.rag.*;
import com.oldnewhome.agent.security.Identity;
import com.oldnewhome.agent.session.*;
import com.oldnewhome.agent.trade.TradeClient;
import com.oldnewhome.agent.usage.UsageService;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ToolBoundaryTests {
 @Test void modelToolOutsideWhitelistIsRejectedBeforeTradeCall() throws Exception {
  AgentProperties props=new AgentProperties("real","",2000,100,12,5,256,"","model","api-key","test-secret-key-at-least-32-bytes-long!!");
  RagService rag=mock(RagService.class);EmbeddingProvider embedding=mock(EmbeddingProvider.class);TradeClient trade=mock(TradeClient.class);ActionService actions=mock(ActionService.class);SessionService sessions=mock(SessionService.class);UsageService usage=mock(UsageService.class);OpenAiClient llm=mock(OpenAiClient.class);ObjectMapper mapper=new ObjectMapper();
  Session session=new Session("s","u","support");when(sessions.newSession(any(),eq("support"))).thenReturn(session);when(rag.search(anyString(),anyInt())).thenReturn(List.of());
  var call=JsonNodeFactory.instance.objectNode().put("id","call");call.putObject("function").put("name","delete_user").put("arguments","{}");var response=JsonNodeFactory.instance.objectNode();response.putArray("choices").addObject().putObject("message").putArray("tool_calls").add(call);when(llm.chat(anyList(),eq("support"))).thenReturn(response);
  ChatService service=new ChatService(props,rag,embedding,trade,actions,sessions,usage,llm,mapper);
  var error=assertThrows(com.oldnewhome.agent.api.ApiException.class,()->service.chat(new ChatRequest(null,"删除用户","support"),new Identity("u","jwt","ip")));
  assertEquals("TOOL_NOT_ALLOWED",error.code());verifyNoInteractions(trade);
 }
 @Test void secondModelRequestContainsProtocolCompliantToolMessages() throws Exception {
  AgentProperties props=new AgentProperties("real","",2000,100,12,5,256,"","model","api-key","test-secret-key-at-least-32-bytes-long!!");
  RagService rag=mock(RagService.class);EmbeddingProvider embedding=mock(EmbeddingProvider.class);TradeClient trade=mock(TradeClient.class);ActionService actions=mock(ActionService.class);SessionService sessions=mock(SessionService.class);UsageService usage=mock(UsageService.class);OpenAiClient llm=mock(OpenAiClient.class);ObjectMapper mapper=new ObjectMapper();
  Session session=new Session("s","u","support");when(sessions.newSession(any(),eq("support"))).thenReturn(session);when(rag.search(anyString(),anyInt())).thenReturn(List.of());
  var call=JsonNodeFactory.instance.objectNode().put("id","call_123");call.put("type","function");call.putObject("function").put("name","query_my_orders").put("arguments","{}");var response=JsonNodeFactory.instance.objectNode();response.putArray("choices").addObject().putObject("message").putArray("tool_calls").add(call);
  var finalResponse=JsonNodeFactory.instance.objectNode();finalResponse.putArray("choices").addObject().putObject("message").put("content","已查询。");when(llm.chat(anyList(),eq("support"))).thenReturn(response,finalResponse);when(trade.get(contains("/api/orders/mine"),any())).thenReturn(JsonNodeFactory.instance.objectNode().put("records","[]"));
  ChatService service=new ChatService(props,rag,embedding,trade,actions,sessions,usage,llm,mapper);service.chat(new ChatRequest(null,"查询我的订单","support"),new Identity("u","jwt","ip"));
  var requests=org.mockito.ArgumentCaptor.forClass(List.class);verify(llm,times(2)).chat(requests.capture(),eq("support"));List<?> second=(List<?>)requests.getAllValues().get(1);
  Map<?,?> assistant=(Map<?,?>)second.get(second.size()-2),tool=(Map<?,?>)second.get(second.size()-1);
  assertEquals("assistant",assistant.get("role"));assertTrue(assistant.containsKey("tool_calls"));assertEquals("call_123",((com.fasterxml.jackson.databind.JsonNode)((List<?>)assistant.get("tool_calls")).get(0)).path("id").asText());
  assertEquals("tool",tool.get("role"));assertEquals("call_123",tool.get("tool_call_id"));assertTrue(tool.containsKey("content"));
 }
}
