package com.campus.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.trade.common.ApiException;
import com.campus.trade.common.CurrentUser;
import com.campus.trade.entity.*;
import com.campus.trade.mapper.*;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Notifications are inserted directly in the caller's transaction: simple and reliable for MVP volumes, without MQ operational/test dependencies. */
@Service
public class NotificationService {
    private final NotificationMapper notifications; private final WantBuyMapper wants; private final FavoriteMapper favorites;
    public NotificationService(NotificationMapper notifications,WantBuyMapper wants,FavoriteMapper favorites){this.notifications=notifications;this.wants=wants;this.favorites=favorites;}
    @Transactional public void add(long userId,String type,String title,String content){Notification n=new Notification();n.setUserId(userId);n.setType(type);n.setTitle(title);n.setContent(content);n.setIsRead(false);notifications.insert(n);}
    @Transactional public void matchWantBuys(Product p){
        // MVP matching is exact category equality plus literal, case-insensitive keyword containment in the title; budget must cover price.
        List<WantBuy> open=wants.selectList(new LambdaQueryWrapper<WantBuy>().eq(WantBuy::getStatus,"OPEN").eq(WantBuy::getCategory,p.getCategory()));
        for(WantBuy w:open)if(p.getTitle().toLowerCase(java.util.Locale.ROOT).contains(w.getKeywords().trim().toLowerCase(java.util.Locale.ROOT))&&p.getPrice().compareTo(w.getBudget())<=0)add(w.getBuyerId(),"WANT_BUY_MATCH","发现符合求购的商品",p.getTitle()+"，售价 "+p.getPrice());
    }
    @Transactional public void notifyFavorites(Product p,String type,String title,String content){for(Favorite f:favorites.selectList(new LambdaQueryWrapper<Favorite>().eq(Favorite::getProductId,p.getId())))add(f.getUserId(),type,title,content);}
    public Page<Notification> mine(int page,int size){validate(page,size);return notifications.selectPage(new Page<>(page,size),new LambdaQueryWrapper<Notification>().eq(Notification::getUserId,CurrentUser.id()).orderByDesc(Notification::getCreatedAt));}
    public long unreadCount(){return notifications.selectCount(new LambdaQueryWrapper<Notification>().eq(Notification::getUserId,CurrentUser.id()).eq(Notification::getIsRead,false));}
    @Transactional public void markRead(long id){Notification n=notifications.selectById(id);if(n==null)throw ApiException.notFound();if(!n.getUserId().equals(CurrentUser.id()))throw ApiException.forbidden();n.setIsRead(true);notifications.updateById(n);}
    static void validate(int page,int size){if(page<1||size<1||size>100)throw ApiException.badRequest("Invalid page or size");}
}
