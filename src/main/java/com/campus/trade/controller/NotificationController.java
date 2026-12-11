package com.campus.trade.controller;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page; import com.campus.trade.common.ApiResponse; import com.campus.trade.entity.Notification; import com.campus.trade.service.NotificationService; import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/notifications") public class NotificationController {private final NotificationService service;public NotificationController(NotificationService service){this.service=service;}
 @GetMapping("/mine") public ApiResponse<Page<Notification>> mine(@RequestParam(defaultValue="1")int page,@RequestParam(defaultValue="20")int size){return ApiResponse.ok(service.mine(page,size));}
 @GetMapping("/unread-count") public ApiResponse<Long> unread(){return ApiResponse.ok(service.unreadCount());}
 @PostMapping("/{id}/read") public ApiResponse<Void> read(@PathVariable long id){service.markRead(id);return ApiResponse.ok(null);}
}
