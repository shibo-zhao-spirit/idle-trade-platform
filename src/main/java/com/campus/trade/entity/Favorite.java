package com.campus.trade.entity;
import com.baomidou.mybatisplus.annotation.*; import java.time.LocalDateTime;
@TableName("favorite") public class Favorite { @TableId(type=IdType.AUTO) private Long id; private Long userId; private Long productId; private LocalDateTime createdAt;
public Long getId(){return id;} public void setId(Long v){id=v;} public Long getUserId(){return userId;} public void setUserId(Long v){userId=v;} public Long getProductId(){return productId;} public void setProductId(Long v){productId=v;} public LocalDateTime getCreatedAt(){return createdAt;} public void setCreatedAt(LocalDateTime v){createdAt=v;} }
