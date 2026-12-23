package com.oldnewhome.agent.agent;
import com.fasterxml.jackson.databind.JsonNode;import com.oldnewhome.agent.api.ApiException;import com.oldnewhome.agent.config.AgentProperties;
import org.slf4j.Logger;import org.slf4j.LoggerFactory;import org.springframework.http.*;import org.springframework.stereotype.Component;import org.springframework.web.client.*;import java.util.*;
@Component public class OpenAiClient {
 private static final Logger log=LoggerFactory.getLogger(OpenAiClient.class);
 private final AgentProperties p;private final RestClient client;
 public OpenAiClient(AgentProperties p){this.p=p;client=RestClient.builder().baseUrl(p.llmBaseUrl()).build();}
 public JsonNode chat(List<Map<String,Object>> messages){return chat(messages,"support");}
 public JsonNode chat(List<Map<String,Object>> messages,String scene){try{return client.post().uri("/chat/completions").header(HttpHeaders.AUTHORIZATION,"Bearer "+p.llmApiKey()).contentType(MediaType.APPLICATION_JSON).body(Map.of("model",p.llmModel(),"messages",messages,"temperature",0,"tools",tools(scene),"tool_choice","auto")).retrieve().body(JsonNode.class);}
 catch(RestClientException e){logFailure(e);throw new ApiException("LLM_UNAVAILABLE","模型服务暂时不可用",HttpStatus.BAD_GATEWAY);}}
 private void logFailure(RestClientException e){if(e instanceof RestClientResponseException response){String body=response.getResponseBodyAsString();String summary=body.length()>500?body.substring(0,500)+"…":body;log.error("LLM request failed: status={}, responseBodySummary={}, exceptionType={}",response.getStatusCode().value(),summary,e.getClass().getSimpleName());}else log.error("LLM request failed: status=unavailable, responseBodySummary=<none>, exceptionType={}",e.getClass().getSimpleName());}
 private List<Map<String,Object>> tools(String scene){return List.of(tool("query_my_orders","查询当前用户订单",Map.of("type","object","properties",Map.of("page",Map.of("type","integer"),"size",Map.of("type","integer"),"status",Map.of("type","string")),"additionalProperties",false)),tool("query_product","按商品 ID 或关键词查询商品",Map.of("type","object","properties",Map.of("id",Map.of("type","integer"),"keyword",Map.of("type","string")),"additionalProperties",false)),tool("cancel_order","创建待确认的待支付订单取消动作",Map.of("type","object","properties",Map.of("id",Map.of("type","integer")),"required",List.of("id"),"additionalProperties",false)));}
 private Map<String,Object> tool(String n,String d,Map<String,Object>s){return Map.of("type","function","function",Map.of("name",n,"description",d,"parameters",s));}
}
