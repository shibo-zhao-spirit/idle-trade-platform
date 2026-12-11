package com.campus.trade.controller;
import com.campus.trade.common.ApiResponse; import com.campus.trade.dto.ReviewRequest; import com.campus.trade.entity.Review; import com.campus.trade.service.ReviewService; import jakarta.validation.Valid; import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/orders/{orderId}/reviews") public class ReviewController {private final ReviewService service;public ReviewController(ReviewService service){this.service=service;}
 @PostMapping public ApiResponse<Review> create(@PathVariable long orderId,@Valid @RequestBody ReviewRequest r){return ApiResponse.ok(service.create(orderId,r));}
}
