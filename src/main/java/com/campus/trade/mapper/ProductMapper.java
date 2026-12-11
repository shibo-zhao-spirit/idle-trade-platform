package com.campus.trade.mapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper; import com.campus.trade.entity.Product;
public interface ProductMapper extends BaseMapper<Product> {
    @org.apache.ibatis.annotations.Update("UPDATE product SET stock = stock - 1, status = CASE WHEN stock - 1 = 0 THEN 'SOLD_OUT' ELSE status END WHERE id = #{id} AND stock > 0 AND status = 'ON_SALE'")
    int reserveOne(@org.apache.ibatis.annotations.Param("id") long id);
    @org.apache.ibatis.annotations.Update("UPDATE product SET stock = stock + 1, status = 'ON_SALE' WHERE id = #{id} AND status IN ('ON_SALE','SOLD_OUT')")
    int releaseOne(@org.apache.ibatis.annotations.Param("id") long id);
}
