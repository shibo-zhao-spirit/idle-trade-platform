package com.oldnewhome.agent.api;
import org.springframework.http.ResponseEntity;import org.springframework.web.bind.annotation.*;
@RestControllerAdvice public class ApiExceptionHandler {
 @ExceptionHandler(ApiException.class) public ResponseEntity<ApiEnvelope<Void>> known(ApiException e){return ResponseEntity.status(e.status()).body(ApiEnvelope.fail(e.code(),e.getMessage()));}
 @ExceptionHandler(Exception.class) public ResponseEntity<ApiEnvelope<Void>> unknown(Exception e){return ResponseEntity.internalServerError().body(ApiEnvelope.fail("INTERNAL_ERROR","请求处理失败"));}
}
