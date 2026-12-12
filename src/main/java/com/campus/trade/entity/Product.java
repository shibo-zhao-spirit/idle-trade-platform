package com.campus.trade.entity;
import com.baomidou.mybatisplus.annotation.*;
import java.math.BigDecimal; import java.time.LocalDateTime;
@TableName("product")
public class Product {
    @TableId(type=IdType.AUTO) private Long id; private Long sellerId; private String category; private String title; private String description; private BigDecimal price; private Integer stock; private String status; private String imageUrl;
    @TableField(exist=false) private String sellerNickname; @TableField(exist=false) private Integer sellerCreditScore;
    @TableField(fill=FieldFill.INSERT) private LocalDateTime createdAt; @TableField(fill=FieldFill.INSERT_UPDATE) private LocalDateTime updatedAt;
    public Long getId(){return id;} public void setId(Long v){id=v;} public Long getSellerId(){return sellerId;} public void setSellerId(Long v){sellerId=v;} public String getCategory(){return category;} public void setCategory(String v){category=v;}
    public String getTitle(){return title;} public void setTitle(String v){title=v;} public String getDescription(){return description;} public void setDescription(String v){description=v;} public BigDecimal getPrice(){return price;} public void setPrice(BigDecimal v){price=v;} public Integer getStock(){return stock;} public void setStock(Integer v){stock=v;} public String getStatus(){return status;} public void setStatus(String v){status=v;}
    public String getImageUrl(){return imageUrl;} public void setImageUrl(String v){imageUrl=v;}
    public LocalDateTime getCreatedAt(){return createdAt;} public void setCreatedAt(LocalDateTime v){createdAt=v;} public LocalDateTime getUpdatedAt(){return updatedAt;} public void setUpdatedAt(LocalDateTime v){updatedAt=v;}
    public String getSellerNickname(){return sellerNickname;} public void setSellerNickname(String v){sellerNickname=v;} public Integer getSellerCreditScore(){return sellerCreditScore;} public void setSellerCreditScore(Integer v){sellerCreditScore=v;}
}
