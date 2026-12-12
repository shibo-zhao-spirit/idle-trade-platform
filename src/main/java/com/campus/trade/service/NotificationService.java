package com.campus.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.trade.common.ApiException;
import com.campus.trade.common.CurrentUser;
import com.campus.trade.entity.*;
import com.campus.trade.mapper.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Creates notification events in the caller's transaction and keeps synchronous persistence as the messaging-off fallback. */
@Service
public class NotificationService {
    private final NotificationMapper notifications; private final WantBuyMapper wants; private final FavoriteMapper favorites;
    private final LocalMessageMapper messages; private final ObjectMapper json; private final boolean messagingEnabled;
    public NotificationService(NotificationMapper notifications,WantBuyMapper wants,FavoriteMapper favorites,LocalMessageMapper messages,ObjectMapper json,
                               @Value("${app.messaging.enabled:true}") boolean messagingEnabled){this.notifications=notifications;this.wants=wants;this.favorites=favorites;this.messages=messages;this.json=json;this.messagingEnabled=messagingEnabled;}
    @Transactional public void add(long userId,String type,String title,String content){add(userId,type,title,content,null,null);}
    @Transactional public void add(long userId,String type,String title,String content,String relatedType,Long relatedId){
        String eventId=UUID.randomUUID().toString();
        if(!messagingEnabled){notifications.insert(toNotification(new NotificationEvent(eventId,userId,type,title,content,relatedType,relatedId)));return;}
        NotificationEvent event=new NotificationEvent(eventId,userId,type,title,content,relatedType,relatedId);
        LocalMessage message=new LocalMessage();message.setBusinessType("NOTIFICATION");message.setBusinessId(relatedId==null?0L:relatedId);
        try{message.setMessageBody(json.writeValueAsString(event));}catch(Exception e){throw new IllegalStateException("Cannot serialize notification event",e);}
        message.setStatus("PENDING");message.setRetryCount(0);messages.insert(message);
    }
    static Notification toNotification(NotificationEvent event){Notification n=new Notification();n.setEventId(event.eventId());n.setUserId(event.userId());n.setType(event.type());n.setTitle(event.title());n.setContent(event.content());n.setIsRead(false);n.setRelatedType(event.relatedType());n.setRelatedId(event.relatedId());return n;}
    @Transactional public void matchWantBuys(Product p){
        // MVP matching is exact category equality plus literal, case-insensitive keyword containment in the title; budget must cover price.
        List<WantBuy> open=wants.selectList(new LambdaQueryWrapper<WantBuy>().eq(WantBuy::getStatus,"OPEN").eq(WantBuy::getCategory,p.getCategory()));
        for(WantBuy w:open)if(p.getTitle().toLowerCase(java.util.Locale.ROOT).contains(w.getKeywords().trim().toLowerCase(java.util.Locale.ROOT))&&p.getPrice().compareTo(w.getBudget())<=0)add(w.getBuyerId(),"WANT_BUY_MATCH","发现符合求购的商品",p.getTitle()+"，售价 "+p.getPrice(),"PRODUCT",p.getId());
    }
    @Transactional public void notifyFavorites(Product p,String type,String title,String content){for(Favorite f:favorites.selectList(new LambdaQueryWrapper<Favorite>().eq(Favorite::getProductId,p.getId())))add(f.getUserId(),type,title,content,"PRODUCT",p.getId());}
    public Page<Notification> mine(int page,int size){validate(page,size);return notifications.selectPage(new Page<>(page,size),new LambdaQueryWrapper<Notification>().eq(Notification::getUserId,CurrentUser.id()).orderByDesc(Notification::getCreatedAt));}
    public long unreadCount(){return notifications.selectCount(new LambdaQueryWrapper<Notification>().eq(Notification::getUserId,CurrentUser.id()).eq(Notification::getIsRead,false));}
    @Transactional public void markRead(long id){Notification n=notifications.selectById(id);if(n==null)throw ApiException.notFound();if(!n.getUserId().equals(CurrentUser.id()))throw ApiException.forbidden();n.setIsRead(true);notifications.updateById(n);}
    static void validate(int page,int size){if(page<1||size<1||size>100)throw ApiException.badRequest("Invalid page or size");}
}
