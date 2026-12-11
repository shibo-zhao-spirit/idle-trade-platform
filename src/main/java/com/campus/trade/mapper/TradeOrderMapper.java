package com.campus.trade.mapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper; import com.campus.trade.entity.TradeOrder;
public interface TradeOrderMapper extends BaseMapper<TradeOrder> {
    @org.apache.ibatis.annotations.Update("UPDATE trade_order SET status='CANCELLED' WHERE id=#{id} AND status='PENDING_PAYMENT'") int cancelPending(@org.apache.ibatis.annotations.Param("id") long id);
    @org.apache.ibatis.annotations.Update("UPDATE trade_order SET status='PAID', payment_serial_no=#{serial} WHERE id=#{id} AND status='PENDING_PAYMENT'") int payPending(@org.apache.ibatis.annotations.Param("id") long id, @org.apache.ibatis.annotations.Param("serial") String serial);
    @org.apache.ibatis.annotations.Update("UPDATE trade_order SET status='COMPLETED' WHERE id=#{id} AND status='PAID'") int completePaid(@org.apache.ibatis.annotations.Param("id") long id);
}
