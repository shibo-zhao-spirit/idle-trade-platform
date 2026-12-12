package com.campus.trade.entity;

/** Immutable payload persisted in the local-message outbox and delivered to the notification queue. */
public record NotificationEvent(String eventId, long userId, String type, String title, String content,
                                String relatedType, Long relatedId) { }
