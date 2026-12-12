package com.campus.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.trade.common.ApiException;
import com.campus.trade.common.CurrentUser;
import com.campus.trade.entity.LocalMessage;
import com.campus.trade.entity.Product;
import com.campus.trade.entity.TradeOrder;
import com.campus.trade.entity.User;
import com.campus.trade.mapper.LocalMessageMapper;
import com.campus.trade.mapper.ProductMapper;
import com.campus.trade.mapper.TradeOrderMapper;
import com.campus.trade.mapper.UserMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {
    private final ProductMapper products;
    private final UserMapper users;
    private final TradeOrderMapper orders;
    private final LocalMessageMapper messages;
    private final ProductService productService;
    private final NotificationService notifications;
    private final ObjectMapper json;
    private final long timeoutMinutes;

    public OrderService(ProductMapper products, UserMapper users, TradeOrderMapper orders, LocalMessageMapper messages,
                        ProductService productService, NotificationService notifications, ObjectMapper json,
                        @Value("${app.order.timeout-minutes:15}") long timeoutMinutes) {
        this.products = products; this.users = users; this.orders = orders; this.messages = messages;
        this.productService = productService; this.notifications = notifications; this.json = json; this.timeoutMinutes = timeoutMinutes;
    }

    @Transactional
    public TradeOrder create(long productId) { return create(productId, null, CurrentUser.id()); }

    /** Reuses the normal order transaction and stock reservation, with an agreed bargain price when supplied. */
    @Transactional
    public TradeOrder create(long productId, BigDecimal agreedPrice) { return create(productId, agreedPrice, CurrentUser.id()); }

    @Transactional
    public TradeOrder create(long productId, BigDecimal agreedPrice, long buyerId) {
        return create(productId, agreedPrice, buyerId, true);
    }

    @Transactional
    public TradeOrder createFromBargain(long productId, BigDecimal agreedPrice, long buyerId) {
        return create(productId, agreedPrice, buyerId, false);
    }

    private TradeOrder create(long productId, BigDecimal agreedPrice, long buyerId, boolean notifySeller) {
        if (agreedPrice != null && agreedPrice.signum() <= 0) throw ApiException.badRequest("Deal price must be positive");
        User buyer = users.selectById(buyerId);
        if (buyer == null) throw ApiException.notFound();
        // 信用分低于 60 的用户禁止下单，作为 MVP 的交易准入门槛。
        if (buyer.getCreditScore() == null || buyer.getCreditScore() < 60) throw ApiException.forbidden();
        Product product = products.selectById(productId);
        if (product == null) throw ApiException.notFound();
        if (product.getSellerId().equals(buyerId)) throw ApiException.badRequest("Cannot buy your own product");
        if (!"ON_SALE".equals(product.getStatus())) throw ApiException.badRequest("Product is not on sale");
        if (products.reserveOne(productId) == 0) throw ApiException.badRequest("Product is sold out");
        TradeOrder order = new TradeOrder(); order.setBuyerId(buyerId); order.setSellerId(product.getSellerId());
        order.setProductId(productId); order.setDealPrice(agreedPrice == null ? product.getPrice() : agreedPrice); order.setStatus("PENDING_PAYMENT");
        order.setTimeoutAt(LocalDateTime.now().plusMinutes(timeoutMinutes)); orders.insert(order);
        LocalMessage message = new LocalMessage(); message.setBusinessType("ORDER_TIMEOUT"); message.setBusinessId(order.getId());
        try { message.setMessageBody(json.writeValueAsString(Map.of("orderId", order.getId()))); }
        catch (Exception e) { throw new IllegalStateException("Cannot serialize order timeout message", e); }
        message.setStatus("PENDING"); message.setRetryCount(0); messages.insert(message);
        productService.invalidate(productId);
        if (notifySeller && buyerId != product.getSellerId()) notifications.add(product.getSellerId(), "ORDER_CREATED", "收到新订单", product.getTitle()+"，金额 "+order.getDealPrice()+"，订单号 "+order.getId(), "ORDER", order.getId());
        return order;
    }

    @Transactional
    public void payCallback(long orderId, String serial, BigDecimal amount) {
        TradeOrder order = orders.selectById(orderId);
        if (order == null) throw ApiException.notFound();
        if ("PAID".equals(order.getStatus()) || "COMPLETED".equals(order.getStatus())) {
            if (serial.equals(order.getPaymentSerialNo())) return;
            throw ApiException.badRequest("Order already paid with another serial number");
        }
        if ("CANCELLED".equals(order.getStatus())) {
            // 真实支付场景收到已取消订单的成功回调应发起退款；MVP 暂拒绝该回调。
            throw ApiException.badRequest("Cancelled order cannot be paid; refund is required in production");
        }
        if (order.getDealPrice().compareTo(amount) != 0) throw ApiException.badRequest("Payment amount does not match order");
        if (orders.payPending(orderId, serial) == 0) {
            TradeOrder latest = orders.selectById(orderId);
            if (latest != null && ("PAID".equals(latest.getStatus()) || "COMPLETED".equals(latest.getStatus()))) {
                if (serial.equals(latest.getPaymentSerialNo())) return;
                throw ApiException.badRequest("Order already paid with another serial number");
            }
            throw ApiException.badRequest("Order is no longer awaiting payment");
        }
        Product product = products.selectById(order.getProductId());
        String item = product == null ? "订单号 "+orderId : product.getTitle()+"，订单号 "+orderId;
        notifications.add(order.getSellerId(), "ORDER_PAID", "订单已支付", item+"，金额 "+order.getDealPrice(), "ORDER", orderId);
        notifications.add(order.getBuyerId(), "ORDER_PAID", "支付成功", item+"，金额 "+order.getDealPrice(), "ORDER", orderId);
    }

    @Transactional
    public boolean closeTimedOut(long orderId) {
        TradeOrder order = orders.selectById(orderId);
        if (order == null || orders.cancelPending(orderId) == 0) return false;
        products.releaseOne(order.getProductId()); productService.invalidate(order.getProductId());
        notifyOrderParties(order, "ORDER_TIMEOUT_CLOSED", "订单超时关闭", "已超时关闭，金额 "+order.getDealPrice());
        return true;
    }

    @Transactional
    public TradeOrder cancel(long orderId) {
        TradeOrder order = orders.selectById(orderId);
        if (order == null) throw ApiException.notFound();
        if (!order.getBuyerId().equals(CurrentUser.id())) throw ApiException.forbidden();
        if (!"PENDING_PAYMENT".equals(order.getStatus())) throw ApiException.badRequest("Only pending orders can be cancelled");
        if (orders.cancelPending(orderId) == 0) throw ApiException.badRequest("Order is no longer awaiting payment");
        products.releaseOne(order.getProductId());
        productService.invalidate(order.getProductId());
        Product product=products.selectById(order.getProductId());
        notifications.add(order.getSellerId(), "ORDER_CANCELLED", "买家取消订单", orderItem(product,order)+"，金额 "+order.getDealPrice(), "ORDER", orderId);
        return orders.selectById(orderId);
    }

    public Page<TradeOrder> myOrders(int page, int size) { return list(page, size, true); }
    public Page<TradeOrder> soldOrders(int page, int size) { return list(page, size, false); }
    private Page<TradeOrder> list(int page, int size, boolean buyer) {
        if (page < 1 || size < 1 || size > 100) throw ApiException.badRequest("Invalid page or size");
        Page<TradeOrder> result = orders.selectPage(new Page<>(page, size), new LambdaQueryWrapper<TradeOrder>()
                .eq(buyer ? TradeOrder::getBuyerId : TradeOrder::getSellerId, CurrentUser.id()).orderByDesc(TradeOrder::getCreatedAt));
        fillNicknames(result.getRecords()); return result;
    }
    public TradeOrder detail(long id) {
        TradeOrder order = orders.selectById(id); if (order == null) throw ApiException.notFound();
        long userId = CurrentUser.id(); if (!order.getBuyerId().equals(userId) && !order.getSellerId().equals(userId)) throw ApiException.forbidden();
        fillNicknames(List.of(order)); return order;
    }
    private void fillNicknames(List<TradeOrder> records) {
        if (records == null || records.isEmpty()) return;
        List<Long> ids = records.stream().flatMap(o -> java.util.stream.Stream.of(o.getBuyerId(), o.getSellerId())).filter(java.util.Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) return;
        Map<Long, User> byId = users.selectBatchIds(ids).stream().collect(Collectors.toMap(User::getId, Function.identity()));
        records.forEach(o -> { User buyer = byId.get(o.getBuyerId()), seller = byId.get(o.getSellerId()); if (buyer != null) o.setBuyerNickname(buyer.getNickname()); if (seller != null) o.setSellerNickname(seller.getNickname()); });
    }
    @Transactional
    public TradeOrder complete(long id) {
        TradeOrder order = orders.selectById(id); if (order == null) throw ApiException.notFound();
        if (!order.getBuyerId().equals(CurrentUser.id())) throw ApiException.forbidden();
        if (orders.completePaid(id) == 0) throw ApiException.badRequest("Only paid orders can be completed");
        Product product=products.selectById(order.getProductId());
        notifications.add(order.getSellerId(), "ORDER_COMPLETED", "订单已完成，待评价", orderItem(product,order)+"，金额 "+order.getDealPrice(), "ORDER", id);
        return orders.selectById(id);
    }

    private void notifyOrderParties(TradeOrder order,String type,String title,String detail){Product product=products.selectById(order.getProductId());String content=orderItem(product,order)+"，"+detail;notifications.add(order.getBuyerId(),type,title,content,"ORDER",order.getId());if(!order.getSellerId().equals(order.getBuyerId()))notifications.add(order.getSellerId(),type,title,content,"ORDER",order.getId());}
    private String orderItem(Product product,TradeOrder order){return (product==null?"订单号 "+order.getId():product.getTitle()+"，订单号 "+order.getId());}
}
