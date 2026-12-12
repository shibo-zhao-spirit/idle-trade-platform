package com.campus.trade.controller;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page; import com.campus.trade.common.ApiResponse; import com.campus.trade.dto.ProductRequest; import com.campus.trade.entity.Product; import com.campus.trade.service.ProductService; import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/products") public class ProductController { private final ProductService products; public ProductController(ProductService products){this.products=products;}
@PostMapping public ApiResponse<Product> create(@Valid @RequestBody ProductRequest r){return ApiResponse.ok(products.create(r));}
@GetMapping public ApiResponse<Page<Product>> list(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size,@RequestParam(required=false) String category,@RequestParam(required=false) String keyword){return ApiResponse.ok(products.list(page,size,category,keyword));}
@GetMapping("/mine") public ApiResponse<Page<Product>> mine(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size){return ApiResponse.ok(products.mine(page,size));}
@GetMapping("/{id}") public ApiResponse<Product> detail(@PathVariable long id){return ApiResponse.ok(products.detail(id));}
@PutMapping("/{id}") public ApiResponse<Product> update(@PathVariable long id,@Valid @RequestBody ProductRequest r){return ApiResponse.ok(products.update(id,r));}
@PatchMapping("/{id}/status") public ApiResponse<Product> status(@PathVariable long id,@RequestParam String status){return ApiResponse.ok(products.setStatus(id,status));} }
