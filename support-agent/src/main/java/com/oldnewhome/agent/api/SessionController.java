package com.oldnewhome.agent.api;
import com.oldnewhome.agent.security.*;import com.oldnewhome.agent.session.*;import com.oldnewhome.agent.api.ApiException;import jakarta.servlet.http.HttpServletRequest;import org.springframework.web.bind.annotation.*;import java.util.*;
@RestController @RequestMapping("/api/sessions") public class SessionController {
 private final SessionService sessions;public SessionController(SessionService s){sessions=s;}private Identity id(HttpServletRequest r){return (Identity)r.getAttribute(AuthFilter.IDENTITY);}
 @GetMapping public ApiEnvelope<List<SessionSummary>> list(@RequestParam(required=false) String scene,HttpServletRequest r){return ApiEnvelope.ok(sessions.list(id(r),scene==null?null:valid(scene)));}
 @PostMapping public ApiEnvelope<SessionSummary> create(@RequestBody(required=false) Map<String,String> body,HttpServletRequest r){return ApiEnvelope.ok(sessions.create(id(r),body==null?"support":valid(body.get("scene"))));}
 @GetMapping("/{id}") public ApiEnvelope<SessionDetail> detail(@PathVariable String id,HttpServletRequest r){return ApiEnvelope.ok(sessions.detail(id,id(r)));}
 @DeleteMapping("/{id}") public ApiEnvelope<Map<String,Object>> delete(@PathVariable String id,HttpServletRequest r){sessions.delete(id,id(r));return ApiEnvelope.ok(Map.of("id",id,"deleted",true));}
 private String valid(String scene){String s=scene==null?"support":scene;if(!s.equals("support")&&!s.equals("seller"))throw new ApiException("INVALID_SCENE","scene 只能是 support 或 seller",org.springframework.http.HttpStatus.BAD_REQUEST);return s;}
}
