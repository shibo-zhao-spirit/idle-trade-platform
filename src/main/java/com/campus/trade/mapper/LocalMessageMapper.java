package com.campus.trade.mapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper; import com.campus.trade.entity.LocalMessage;
public interface LocalMessageMapper extends BaseMapper<LocalMessage> {
    @org.apache.ibatis.annotations.Select("SELECT * FROM local_message WHERE status='PENDING' ORDER BY id LIMIT #{limit}") java.util.List<LocalMessage> pending(@org.apache.ibatis.annotations.Param("limit") int limit);
    @org.apache.ibatis.annotations.Update("UPDATE local_message SET status='SENT' WHERE id=#{id} AND status='PENDING'") int markSent(@org.apache.ibatis.annotations.Param("id") long id);
    @org.apache.ibatis.annotations.Update("UPDATE local_message SET retry_count=retry_count+1 WHERE id=#{id} AND status='PENDING'") int incrementRetry(@org.apache.ibatis.annotations.Param("id") long id);
}
