package com.oldnewhome.agent.action;
import com.fasterxml.jackson.databind.JsonNode;import com.oldnewhome.agent.api.ApiException;import com.oldnewhome.agent.config.AgentProperties;import com.oldnewhome.agent.security.Identity;import com.oldnewhome.agent.trade.TradeClient;import com.oldnewhome.agent.session.SessionService;
import org.springframework.http.HttpStatus;import org.springframework.stereotype.Service;import java.time.Instant;import java.util.*;import java.util.concurrent.ConcurrentHashMap;
@Service public class ActionService {
 private final TradeClient trade;private final AgentProperties props;private final SessionService sessions;private final Map<String,PendingAction> actions=new ConcurrentHashMap<>();
 public ActionService(TradeClient t,AgentProperties p,SessionService s){trade=t;props=p;sessions=s;}
 public PendingAction prepare(long orderId,Identity id){JsonNode order=trade.get("/api/orders/"+orderId,id);
  if(!"PENDING_PAYMENT".equals(order.path("status").asText()))throw new ApiException("ORDER_NOT_CANCELLABLE","只有待支付订单可以取消",HttpStatus.CONFLICT);
  String summary="订单 #"+orderId+"，金额 "+order.path("dealPrice").asText("");
  PendingAction a=new PendingAction(UUID.randomUUID().toString(),id.userId(),orderId,summary,Instant.now().plusSeconds(props.actionTtlMinutes()*60L));actions.put(a.id,a);return a;
 }
 public PendingAction prepareForTest(long orderId,Identity id,Instant expiresAt){PendingAction a=new PendingAction(UUID.randomUUID().toString(),id.userId(),orderId,"订单 #"+orderId,expiresAt);actions.put(a.id,a);return a;}
 public PendingAction preparePublish(Map<String,Object> product,Identity id){Map<String,Object> payload=new LinkedHashMap<>();for(String key:List.of("category","title","description","price","stock","imageUrl"))if(product.containsKey(key))payload.put(key,product.get(key));String summary="标题："+payload.get("title")+"；分类："+payload.get("category")+"；价格："+payload.get("price")+"；库存："+payload.get("stock");PendingAction a=new PendingAction(UUID.randomUUID().toString(),id.userId(),"publish_product",0,summary,payload,Instant.now().plusSeconds(props.actionTtlMinutes()*60L));actions.put(a.id,a);return a;}
 public JsonNode confirm(String actionId,Identity id){PendingAction a=actions.get(actionId);
  if(a==null||!a.userId.equals(id.userId()))throw new ApiException("ACTION_NOT_FOUND","待确认操作不存在",HttpStatus.NOT_FOUND);
  if(a.expiresAt.isBefore(Instant.now())){actions.remove(actionId);sessions.updatePendingStatus(actionId,"EXPIRED");throw new ApiException("ACTION_EXPIRED","待确认操作已过期",HttpStatus.GONE);}
  if(!a.used.compareAndSet(false,true))throw new ApiException("ACTION_ALREADY_USED","该操作已确认或正在处理",HttpStatus.CONFLICT);
  try{JsonNode result="publish_product".equals(a.type)?trade.post("/api/products",id,a.payload):trade.post("/api/orders/"+a.orderId+"/cancel",id);sessions.updatePendingStatus(actionId,"CONFIRMED");return result;} finally{actions.remove(actionId);}
 }
}
