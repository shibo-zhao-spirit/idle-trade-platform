package com.campus.trade.controller;
import com.campus.trade.common.ApiResponse; import com.campus.trade.dto.BargainRequest; import com.campus.trade.entity.Bargain; import com.campus.trade.service.BargainService; import jakarta.validation.Valid; import java.util.List; import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/bargains") public class BargainController {private final BargainService service;public BargainController(BargainService service){this.service=service;}
 @PostMapping public ApiResponse<Bargain> offer(@Valid @RequestBody BargainRequest r){return ApiResponse.ok(service.offer(r));}
 @PostMapping("/{id}/accept") public ApiResponse<Bargain> accept(@PathVariable long id){return ApiResponse.ok(service.decide(id,true));}
 @PostMapping("/{id}/reject") public ApiResponse<Bargain> reject(@PathVariable long id){return ApiResponse.ok(service.decide(id,false));}
 @GetMapping("/sent") public ApiResponse<List<Bargain>> sent(){return ApiResponse.ok(service.sent());}
 @GetMapping("/received") public ApiResponse<List<Bargain>> received(){return ApiResponse.ok(service.received());}
}
