package com.campus.trade.service;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper; import com.baomidou.mybatisplus.extension.plugins.pagination.Page; import com.campus.trade.common.*; import com.campus.trade.dto.WantBuyRequest; import com.campus.trade.entity.WantBuy; import com.campus.trade.mapper.WantBuyMapper; import java.util.List; import org.springframework.stereotype.Service;
@Service public class WantBuyService { private final WantBuyMapper mapper; public WantBuyService(WantBuyMapper mapper){this.mapper=mapper;}
 public WantBuy create(WantBuyRequest r){WantBuy w=new WantBuy();w.setBuyerId(CurrentUser.id());w.setCategory(r.category());w.setKeywords(r.keywords().trim());w.setBudget(r.budget());w.setStatus("OPEN");mapper.insert(w);return w;}
 public List<WantBuy> mine(){return mapper.selectList(new LambdaQueryWrapper<WantBuy>().eq(WantBuy::getBuyerId,CurrentUser.id()).orderByDesc(WantBuy::getCreatedAt));}
 public Page<WantBuy> list(int page,int size){if(page<1||size<1||size>100)throw ApiException.badRequest("Invalid page or size");return mapper.selectPage(new Page<>(page,size),new LambdaQueryWrapper<WantBuy>().eq(WantBuy::getStatus,"OPEN").orderByDesc(WantBuy::getCreatedAt));}
 public void close(long id){WantBuy w=mapper.selectById(id);if(w==null)throw ApiException.notFound();if(!w.getBuyerId().equals(CurrentUser.id()))throw ApiException.forbidden();if(!"OPEN".equals(w.getStatus()))throw ApiException.badRequest("Want-buy is not open");w.setStatus("CLOSED");mapper.updateById(w);}
}
