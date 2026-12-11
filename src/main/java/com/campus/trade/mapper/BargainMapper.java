package com.campus.trade.mapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper; import com.campus.trade.entity.Bargain;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
@Mapper
public interface BargainMapper extends BaseMapper<Bargain> {
    @Update("UPDATE bargain SET status = #{status}, order_id = #{orderId} WHERE id = #{id} AND status = 'PENDING'")
    int decidePending(@Param("id") long id, @Param("status") String status, @Param("orderId") Long orderId);
}
