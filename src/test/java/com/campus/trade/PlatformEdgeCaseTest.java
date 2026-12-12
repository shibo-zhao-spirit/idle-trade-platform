package com.campus.trade;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.trade.dto.AuthResponse;
import com.campus.trade.dto.ProductRequest;
import com.campus.trade.entity.*;
import com.campus.trade.mapper.*;
import com.campus.trade.service.OrderService;
import com.campus.trade.common.CurrentUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class PlatformEdgeCaseTest {
    @Autowired MockMvc mvc; @Autowired ObjectMapper json; @Autowired ProductMapper products;
    @Autowired TradeOrderMapper orders; @Autowired OrderService orderService; @Autowired BargainMapper bargains;
    @Autowired FavoriteMapper favorites; @Autowired NotificationMapper notifications; @Autowired UserMapper users;

    @Test void lowCreditCannotPublishOrPlaceOrder() throws Exception {
        AuthResponse low=register("edge-low-credit"), seller=register("edge-credit-seller");
        User lowCreditUser=users.selectById(low.userId()); lowCreditUser.setCreditScore(59); users.updateById(lowCreditUser);
        mvc.perform(post("/api/products").header("Authorization","Bearer "+low.token()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(productRequest(1))))
                .andExpect(status().isForbidden());
        Product p=createProduct(seller,1);
        mvc.perform(post("/api/orders").header("Authorization","Bearer "+low.token()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("productId",p.getId()))))
                .andExpect(status().isForbidden());
        assertEquals(1,products.selectById(p.getId()).getStock());
    }

    @Test void invalidPaymentCallbacksDoNotChangePendingOrCancelledOrders() throws Exception {
        AuthResponse seller=register("edge-pay-seller"), buyer=register("edge-pay-buyer");
        Product pendingProduct=createProduct(seller,1); long pending=createOrder(buyer,pendingProduct);
        payCallback(buyer,pending,"wrong-amount",new BigDecimal("34.00"),400);
        assertEquals("PENDING_PAYMENT",orders.selectById(pending).getStatus());
        Product cancelledProduct=createProduct(seller,1); long cancelled=createOrder(buyer,cancelledProduct);
        mvc.perform(post("/api/orders/"+cancelled+"/cancel").header("Authorization","Bearer "+buyer.token())).andExpect(status().isOk());
        payCallback(buyer,cancelled,"late-payment",new BigDecimal("35.00"),400);
        assertEquals("CANCELLED",orders.selectById(cancelled).getStatus());
        Product paidProduct=createProduct(seller,1); long paid=createOrder(buyer,paidProduct);
        orderService.payCallback(paid,"first-serial",new BigDecimal("35.00"));
        payCallback(buyer,paid,"second-serial",new BigDecimal("35.00"),400);
        assertEquals("first-serial",orders.selectById(paid).getPaymentSerialNo());
    }

    @Test void pendingOrderCannotCompleteAndReviewRequiresCompletion() throws Exception {
        AuthResponse seller=register("edge-state-seller"), buyer=register("edge-state-buyer"); long id=createOrder(buyer,createProduct(seller,1));
        mvc.perform(post("/api/orders/"+id+"/complete").header("Authorization","Bearer "+buyer.token())).andExpect(status().isBadRequest());
        mvc.perform(post("/api/orders/"+id+"/reviews").header("Authorization","Bearer "+buyer.token()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("score",5,"content","not completed"))))
                .andExpect(status().isBadRequest());
    }

    @Test void duplicateCancelIsRejectedWithoutReleasingStockTwice() throws Exception {
        AuthResponse seller=register("edge-cancel-seller"), buyer=register("edge-cancel-buyer"); Product p=createProduct(seller,2); long id=createOrder(buyer,p);
        mvc.perform(post("/api/orders/"+id+"/cancel").header("Authorization","Bearer "+buyer.token())).andExpect(status().isOk());
        assertEquals(2,products.selectById(p.getId()).getStock());
        mvc.perform(post("/api/orders/"+id+"/cancel").header("Authorization","Bearer "+buyer.token())).andExpect(status().isBadRequest());
        assertEquals(2,products.selectById(p.getId()).getStock());
    }

    @Test void favoritedProductOffShelfNotifiesOnceAndFavoriteIsIdempotent() throws Exception {
        AuthResponse seller=register("edge-fav-seller"), fan=register("edge-fav-user"); Product p=createProduct(seller,1);
        mvc.perform(post("/api/favorites/"+p.getId()).header("Authorization","Bearer "+fan.token())).andExpect(status().isOk());
        mvc.perform(post("/api/favorites/"+p.getId()).header("Authorization","Bearer "+fan.token())).andExpect(status().isOk());
        assertEquals(1,favorites.selectCount(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Favorite>().eq(Favorite::getUserId,fan.userId()).eq(Favorite::getProductId,p.getId())));
        mvc.perform(patch("/api/products/"+p.getId()+"/status?status=OFF_SHELF").header("Authorization","Bearer "+seller.token())).andExpect(status().isOk());
        assertEquals(1,notifications.selectCount(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Notification>().eq(Notification::getUserId,fan.userId()).eq(Notification::getType,"PRODUCT_UNAVAILABLE")));
    }

    @Test void expiredOwnAndFullPriceBargainsFollowRules() throws Exception {
        AuthResponse seller=register("edge-bargain-seller"), buyer=register("edge-bargain-buyer"); Product p=createProduct(seller,1);
        long expired=createBargain(buyer,p,new BigDecimal("20.00"));
        bargains.update(new LambdaUpdateWrapper<Bargain>().eq(Bargain::getId,expired).set(Bargain::getCreatedAt,LocalDateTime.now().minusDays(3)));
        mvc.perform(post("/api/bargains/"+expired+"/accept").header("Authorization","Bearer "+seller.token())).andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("EXPIRED"));
        assertEquals(0,orders.selectCount(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<TradeOrder>().eq(TradeOrder::getProductId,p.getId())));
        mvc.perform(post("/api/bargains").header("Authorization","Bearer "+seller.token()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("productId",p.getId(),"offerPrice",20))))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/bargains").header("Authorization","Bearer "+buyer.token()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("productId",p.getId(),"offerPrice",35))))
                .andExpect(status().isBadRequest());
    }

    @Test void selfPurchaseDuplicateRegistrationAndWrongPasswordAreRejected() throws Exception {
        AuthResponse user=register("edge-auth-user"); Product p=createProduct(user,1);
        mvc.perform(post("/api/orders").header("Authorization","Bearer "+user.token()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("productId",p.getId())))).andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("username","edge-auth-user","password","secret-pass-1","nickname","duplicate"))))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("username","edge-auth-user","password","wrong-password"))))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.error").value("INVALID_CREDENTIALS"));
    }

    @Test void notificationCanOnlyBeReadByItsOwner() throws Exception {
        AuthResponse seller=register("edge-notice-seller"), owner=register("edge-notice-owner"), stranger=register("edge-notice-stranger"); Product p=createProduct(seller,1);
        mvc.perform(post("/api/favorites/"+p.getId()).header("Authorization","Bearer "+owner.token())).andExpect(status().isOk());
        mvc.perform(patch("/api/products/"+p.getId()+"/status?status=OFF_SHELF").header("Authorization","Bearer "+seller.token())).andExpect(status().isOk());
        Notification n=notifications.selectOne(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Notification>().eq(Notification::getUserId,owner.userId()));
        mvc.perform(post("/api/notifications/"+n.getId()+"/read").header("Authorization","Bearer "+owner.token())).andExpect(status().isOk());
        assertTrue(notifications.selectById(n.getId()).getIsRead());
        mvc.perform(post("/api/notifications/"+n.getId()+"/read").header("Authorization","Bearer "+stranger.token())).andExpect(status().isForbidden());
    }

    @Test void offShelfCannotBeOrderedAndZeroStockPublishesSoldOut() throws Exception {
        AuthResponse seller=register("edge-stock-seller"), buyer=register("edge-stock-buyer"); Product offShelf=createProduct(seller,1);
        mvc.perform(patch("/api/products/"+offShelf.getId()+"/status?status=OFF_SHELF").header("Authorization","Bearer "+seller.token())).andExpect(status().isOk());
        mvc.perform(post("/api/orders").header("Authorization","Bearer "+buyer.token()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("productId",offShelf.getId())))).andExpect(status().isBadRequest());
        Product soldOut=createProduct(seller,0); assertEquals("SOLD_OUT",soldOut.getStatus());
    }

    private void payCallback(AuthResponse buyer,long id,String serial,BigDecimal amount,int expectedStatus)throws Exception {
        mvc.perform(post("/api/orders/pay-callback").header("Authorization","Bearer "+buyer.token()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("orderId",id,"paymentSerialNo",serial,"amount",amount))))
                .andExpect(status().is(expectedStatus));
    }
    private Product createProduct(AuthResponse seller,int stock)throws Exception {
        String body=mvc.perform(post("/api/products").header("Authorization","Bearer "+seller.token()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(productRequest(stock))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readValue(json.readTree(body).path("data").toString(),Product.class);
    }
    private long createOrder(AuthResponse buyer,Product p)throws Exception {
        String body=mvc.perform(post("/api/orders").header("Authorization","Bearer "+buyer.token()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("productId",p.getId()))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(); return json.readTree(body).path("data").path("id").asLong();
    }
    private long createBargain(AuthResponse buyer,Product p,BigDecimal price)throws Exception {
        String body=mvc.perform(post("/api/bargains").header("Authorization","Bearer "+buyer.token()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("productId",p.getId(),"offerPrice",price))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(); return json.readTree(body).path("data").path("id").asLong();
    }
    private AuthResponse register(String username)throws Exception {
        String body=mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("username",username,"password","secret-pass-1","nickname",username))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(); return json.readValue(json.readTree(body).path("data").toString(),AuthResponse.class);
    }
    private ProductRequest productRequest(int stock){return new ProductRequest("生活用品","Desk lamp","Used desk lamp",new BigDecimal("35.00"),stock,null);}
}
