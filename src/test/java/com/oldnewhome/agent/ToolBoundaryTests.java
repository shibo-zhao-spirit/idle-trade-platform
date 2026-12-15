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
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ToolBoundaryTests {
 @Test void modelToolFromOtherSceneIsRejectedBeforeTradeCall() throws Exception {
  AgentProperties props=new AgentProperties("real","",2000,100,12,5,256,"","model","api-key");
  RagService rag=mock(RagService.class);EmbeddingProvider embedding=mock(EmbeddingProvider.class);TradeClient trade=mock(TradeClient.class);ActionService actions=mock(ActionService.class);SessionService sessions=mock(SessionService.class);UsageService usage=mock(UsageService.class);OpenAiClient llm=mock(OpenAiClient.class);ObjectMapper mapper=new ObjectMapper();
  Session session=new Session("s","u","seller");when(sessions.newSession(any(),eq("seller"))).thenReturn(session);when(rag.search(anyString(),anyInt())).thenReturn(List.of());
  var call=JsonNodeFactory.instance.objectNode().put("id","call");call.putObject("function").put("name","query_my_orders").put("arguments","{}");var response=JsonNodeFactory.instance.objectNode();response.putArray("choices").addObject().putObject("message").putArray("tool_calls").add(call);when(llm.chat(anyList(),eq("seller"))).thenReturn(response);
  ChatService service=new ChatService(props,rag,embedding,trade,actions,sessions,usage,llm,mapper);
  var error=assertThrows(com.oldnewhome.agent.api.ApiException.class,()->service.chat(new ChatRequest(null,"查我的订单","seller"),new Identity("u","jwt","ip")));
  assertEquals("TOOL_NOT_ALLOWED",error.code());verifyNoInteractions(trade);
 }
}
