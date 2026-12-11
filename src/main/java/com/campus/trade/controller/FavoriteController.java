package com.campus.trade.controller;
import com.campus.trade.common.ApiResponse; import com.campus.trade.entity.Product; import com.campus.trade.service.FavoriteService; import java.util.List; import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/favorites") public class FavoriteController {private final FavoriteService service;public FavoriteController(FavoriteService service){this.service=service;}
 @PostMapping("/{productId}") public ApiResponse<Void> add(@PathVariable long productId){service.add(productId);return ApiResponse.ok(null);}
 @DeleteMapping("/{productId}") public ApiResponse<Void> remove(@PathVariable long productId){service.remove(productId);return ApiResponse.ok(null);}
 @GetMapping("/mine") public ApiResponse<List<Product>> mine(){return ApiResponse.ok(service.mine());}
}
