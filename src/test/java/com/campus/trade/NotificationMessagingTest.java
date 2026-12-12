package com.campus.trade;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.trade.entity.LocalMessage;
import com.campus.trade.entity.Notification;
import com.campus.trade.entity.NotificationEvent;
import com.campus.trade.mapper.FavoriteMapper;
import com.campus.trade.mapper.LocalMessageMapper;
import com.campus.trade.mapper.NotificationMapper;
import com.campus.trade.mapper.WantBuyMapper;
import com.campus.trade.service.NotificationConsumer;
import com.campus.trade.service.NotificationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class NotificationMessagingTest {
    @Autowired NotificationService synchronousNotifications;
    @Autowired NotificationMapper notifications;
    @Autowired LocalMessageMapper messages;
    @Autowired WantBuyMapper wants;
    @Autowired FavoriteMapper favorites;
    @Autowired ObjectMapper json;

    @Test
    void enabledPathWritesEventAndConsumerPersistsItOnce() throws Exception {
        NotificationService eventNotifications = new NotificationService(notifications, wants, favorites, messages, json, true);
        eventNotifications.add(87001L, "TEST_EVENT", "测试标题", "测试内容", "ORDER", 87002L);

        LocalMessage outbox = messages.selectOne(new LambdaQueryWrapper<LocalMessage>().eq(LocalMessage::getBusinessType, "NOTIFICATION"));
        assertNotNull(outbox);
        NotificationEvent event = json.readValue(outbox.getMessageBody(), NotificationEvent.class);
        assertNotNull(event.eventId());
        assertEquals(87001L, event.userId());
        assertEquals("TEST_EVENT", event.type());
        assertEquals("测试标题", event.title());
        assertEquals("测试内容", event.content());
        assertEquals("ORDER", event.relatedType());
        assertEquals(87002L, event.relatedId());

        NotificationConsumer consumer = new NotificationConsumer(notifications);
        consumer.onNotification(event);
        consumer.onNotification(event);

        assertEquals(1, notifications.selectCount(new LambdaQueryWrapper<Notification>().eq(Notification::getEventId, event.eventId())));
        Notification stored = notifications.selectOne(new LambdaQueryWrapper<Notification>().eq(Notification::getEventId, event.eventId()));
        assertEquals(event.userId(), stored.getUserId());
        assertEquals(event.relatedType(), stored.getRelatedType());
        assertEquals(event.relatedId(), stored.getRelatedId());
    }

    @Test
    void messagingDisabledPathPersistsNotificationSynchronously() {
        synchronousNotifications.add(87003L, "TEST_SYNC", "同步标题", "同步内容", "PRODUCT", 87004L);

        Notification stored = notifications.selectOne(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getUserId, 87003L).eq(Notification::getType, "TEST_SYNC"));
        assertNotNull(stored);
        assertNotNull(stored.getEventId());
        assertEquals("同步标题", stored.getTitle());
        assertEquals("同步内容", stored.getContent());
        assertEquals("PRODUCT", stored.getRelatedType());
        assertEquals(87004L, stored.getRelatedId());
        assertEquals(0, messages.selectCount(new LambdaQueryWrapper<LocalMessage>().eq(LocalMessage::getBusinessType, "NOTIFICATION")));
    }
}
