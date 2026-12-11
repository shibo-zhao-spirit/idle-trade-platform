package com.campus.trade.controller;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page; import com.campus.trade.common.ApiResponse; import com.campus.trade.dto.WantBuyRequest; import com.campus.trade.entity.WantBuy; import com.campus.trade.service.WantBuyService; import jakarta.validation.Valid; import java.util.List; import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/want-buys") public class WantBuyController {private final WantBuyService service;public WantBuyController(WantBuyService service){this.service=service;}
 @PostMapping public ApiResponse<WantBuy> create(@Valid @RequestBody WantBuyRequest r){return ApiResponse.ok(service.create(r));}
 @GetMapping("/mine") public ApiResponse<List<WantBuy>> mine(){return ApiResponse.ok(service.mine());}
 @GetMapping public ApiResponse<Page<WantBuy>> list(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size){return ApiResponse.ok(service.list(page,size));}
 @PostMapping("/{id}/close") public ApiResponse<Void> close(@PathVariable long id){service.close(id);return ApiResponse.ok(null);}
}
