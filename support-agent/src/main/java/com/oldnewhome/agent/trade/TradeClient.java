package com.oldnewhome.agent.trade;
import com.fasterxml.jackson.databind.JsonNode;import com.oldnewhome.agent.api.ApiException;import com.oldnewhome.agent.config.AgentProperties;import com.oldnewhome.agent.security.Identity;
import org.springframework.http.*;import org.springframework.http.client.SimpleClientHttpRequestFactory;import org.springframework.stereotype.Component;import org.springframework.web.client.*;
@Component public class TradeClient {
 private final RestClient client;
 public TradeClient(AgentProperties p){client=RestClient.builder().baseUrl(p.tradeBaseUrl()).requestFactory(new SimpleClientHttpRequestFactory(){{setConnectTimeout(3000);setReadTimeout(5000);}}).build();}
 public JsonNode get(String path,Identity id){return call(HttpMethod.GET,path,id,null);}
 public JsonNode post(String path,Identity id){return call(HttpMethod.POST,path,id,null);}
 public JsonNode post(String path,Identity id,Object body){return call(HttpMethod.POST,path,id,body);}
 private JsonNode call(HttpMethod method,String path,Identity id,Object body){try{
   JsonNode envelope=client.method(method).uri(path).header(HttpHeaders.AUTHORIZATION,"Bearer "+id.bearer()).contentType(MediaType.APPLICATION_JSON).body(body==null?"":body).retrieve().body(JsonNode.class);
   if(envelope==null||!envelope.path("success").asBoolean())throw new ApiException("TRADE_ERROR","交易平台未能处理请求",HttpStatus.BAD_GATEWAY);
   return envelope.path("data");
  }catch(HttpClientErrorException e){if(e.getStatusCode()==HttpStatus.FORBIDDEN||e.getStatusCode()==HttpStatus.NOT_FOUND)throw new ApiException("TRADE_ACCESS_DENIED","无权访问该订单，或订单不存在",HttpStatus.FORBIDDEN);throw new ApiException("TRADE_ERROR","交易平台拒绝了请求",HttpStatus.BAD_GATEWAY);}
  catch(ResourceAccessException e){throw new ApiException("TRADE_UNAVAILABLE","交易平台暂时不可用",HttpStatus.BAD_GATEWAY);}
 }
}
