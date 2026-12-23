package com.oldnewhome.agent;
import java.nio.charset.StandardCharsets;import java.time.Instant;import java.util.Base64;import javax.crypto.Mac;import javax.crypto.spec.SecretKeySpec;
/** 测试用：以 application.yml 默认 JWT_SECRET 签发合法 HS256 token。 */
final class TestTokens {
 static final String SECRET="local-development-secret-key-change-before-use-123456";
 private TestTokens(){}
 static String bearer(String userId){
  try{
   String h=b64("{\"alg\":\"HS256\",\"typ\":\"JWT\"}");
   String p=b64("{\"sub\":\""+userId+"\",\"exp\":"+(Instant.now().getEpochSecond()+3600)+"}");
   Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
   String sig=Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal((h+"."+p).getBytes(StandardCharsets.US_ASCII)));
   return "Bearer "+h+"."+p+"."+sig;
  }catch(Exception e){throw new RuntimeException(e);}
 }
 private static String b64(String s){return Base64.getUrlEncoder().withoutPadding().encodeToString(s.getBytes(StandardCharsets.UTF_8));}
}
