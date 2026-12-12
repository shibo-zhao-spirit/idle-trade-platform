package com.campus.trade;

import com.campus.trade.dto.AuthResponse; import com.campus.trade.dto.ProductRequest; import com.campus.trade.entity.*; import com.campus.trade.mapper.*; import com.campus.trade.service.OrderService; import com.campus.trade.common.CurrentUser;
import com.fasterxml.jackson.databind.ObjectMapper; import java.math.BigDecimal; import java.util.Map; import java.util.concurrent.CountDownLatch; import java.util.concurrent.Executors; import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test; import org.springframework.beans.factory.annotation.Autowired; import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc; import org.springframework.boot.test.context.SpringBootTest; import org.springframework.http.MediaType; import org.springframework.test.context.ActiveProfiles; import org.springframework.test.web.servlet.MockMvc;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*; import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class PlatformIntegrationTest {
    @Autowired MockMvc mvc; @Autowired ObjectMapper json; @Autowired ProductMapper products; @Autowired TradeOrderMapper orders; @Autowired OrderService orderService; @Autowired BargainMapper bargains; @Autowired NotificationMapper notifications; @Autowired ReviewMapper reviews; @Autowired UserMapper users;

    @Test void bargainAcceptanceUsesOfferPriceAndReservesStockAndRejectionCreatesNoOrder() throws Exception {
        AuthResponse seller=register("bargain-seller"), buyer=register("bargain-buyer"), otherBuyer=register("bargain-other"); Product p=createProduct(seller,2);
        long accepted=createBargain(buyer,p,new BigDecimal("20.00")); mvc.perform(post("/api/bargains/"+accepted+"/accept").header("Authorization","Bearer "+seller.token())).andExpect(status().isOk()); Bargain acceptedBargain=bargains.selectById(accepted);
        org.junit.jupiter.api.Assertions.assertEquals("ACCEPTED",acceptedBargain.getStatus()); org.junit.jupiter.api.Assertions.assertEquals(new BigDecimal("20.00"),orders.selectById(acceptedBargain.getOrderId()).getDealPrice()); org.junit.jupiter.api.Assertions.assertEquals(1,products.selectById(p.getId()).getStock());
        long rejected=createBargain(otherBuyer,p,new BigDecimal("21.00")); mvc.perform(post("/api/bargains/"+rejected+"/reject").header("Authorization","Bearer "+seller.token())).andExpect(status().isOk());
        org.junit.jupiter.api.Assertions.assertEquals("REJECTED",bargains.selectById(rejected).getStatus()); org.junit.jupiter.api.Assertions.assertNull(bargains.selectById(rejected).getOrderId());
    }

    @Test void wantBuyMatchAndFavoritePriceDropNotifyOnlyRelevantUsers() throws Exception {
        AuthResponse seeker=register("want-seeker"), favoriteUser=register("favorite-user"), seller=register("notice-seller");
        mvc.perform(post("/api/want-buys").header("Authorization","Bearer "+seeker.token()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("category","生活用品","keywords","Desk lamp","budget",40)))).andExpect(status().isOk());
        mvc.perform(post("/api/want-buys").header("Authorization","Bearer "+seeker.token()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("category","数码","keywords","Phone","budget",40)))).andExpect(status().isOk());
        Product p=createProduct(seller,1); org.junit.jupiter.api.Assertions.assertEquals(1,notifications.selectCount(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Notification>().eq(Notification::getUserId,seeker.userId()).eq(Notification::getType,"WANT_BUY_MATCH")));
        mvc.perform(post("/api/favorites/"+p.getId()).header("Authorization","Bearer "+favoriteUser.token())).andExpect(status().isOk());
        ProductRequest cheaper=new ProductRequest("生活用品","Desk lamp","Used desk lamp",new BigDecimal("30.00"),1,null);
        mvc.perform(put("/api/products/"+p.getId()).header("Authorization","Bearer "+seller.token()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(cheaper))).andExpect(status().isOk());
        org.junit.jupiter.api.Assertions.assertEquals(1,notifications.selectCount(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Notification>().eq(Notification::getUserId,favoriteUser.userId()).eq(Notification::getType,"PRODUCT_PRICE_DROP")));
    }

    @Test void completedOrderReviewChangesCreditAndDuplicateReviewIsRejected() throws Exception {
        AuthResponse seller=register("review-seller"), buyer=register("review-buyer"); long id=createOrder(buyer,createProduct(seller,1));
        orderService.payCallback(id,"review-payment",new BigDecimal("35.00")); CurrentUser.set(buyer.userId()); try{orderService.complete(id);}finally{CurrentUser.clear();}
        mvc.perform(post("/api/orders/"+id+"/reviews").header("Authorization","Bearer "+buyer.token()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("score",1,"content","poor")))).andExpect(status().isOk());
        org.junit.jupiter.api.Assertions.assertEquals(95,users.selectById(seller.userId()).getCreditScore());
        mvc.perform(post("/api/orders/"+id+"/reviews").header("Authorization","Bearer "+buyer.token()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("score",5)))).andExpect(status().isBadRequest());
    }

    @Test void cannotDecideOthersBargainOrCloseOthersWantBuy() throws Exception {
        AuthResponse seller=register("owner-seller"), buyer=register("owner-buyer"), stranger=register("owner-stranger"); Product p=createProduct(seller,1); long bargain=createBargain(buyer,p,new BigDecimal("20.00"));
        mvc.perform(post("/api/bargains/"+bargain+"/reject").header("Authorization","Bearer "+stranger.token())).andExpect(status().isForbidden());
        String body=mvc.perform(post("/api/want-buys").header("Authorization","Bearer "+buyer.token()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("category","生活用品","keywords","lamp","budget",40)))).andReturn().getResponse().getContentAsString(); long wantId=json.readTree(body).path("data").path("id").asLong();
        mvc.perform(post("/api/want-buys/"+wantId+"/close").header("Authorization","Bearer "+stranger.token())).andExpect(status().isForbidden());
    }

    @Test void acceptingBargainOnSoldOutProductLeavesBargainPending() throws Exception {
        AuthResponse seller=register("sold-bargain-seller"), buyer=register("sold-bargain-buyer"); Product p=createProduct(seller,1); long bargain=createBargain(buyer,p,new BigDecimal("20.00"));
        createOrder(register("sold-bargain-other"),p);
        mvc.perform(post("/api/bargains/"+bargain+"/accept").header("Authorization","Bearer "+seller.token())).andExpect(status().isBadRequest());
        org.junit.jupiter.api.Assertions.assertEquals("PENDING",bargains.selectById(bargain).getStatus());
    }

    @Test void registerLoginAndProtectedRoute() throws Exception {
        String username="auth-user";
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("username",username,"password","secret-pass-1","nickname","Auth"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.token").isNotEmpty());
        String body=mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("username",username,"password","secret-pass-1"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token=json.readTree(body).path("data").path("token").asText();
        mvc.perform(get("/api/products").header("Authorization","Bearer "+token)).andExpect(status().isOk());
        mvc.perform(get("/api/products")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
    }

    @Test void anotherUserCannotModifyProduct() throws Exception {
        AuthResponse owner=register("owner-user"); AuthResponse other=register("other-user");
        Product product=products.selectList(null).stream().filter(p->owner.userId() == p.getSellerId()).findFirst().orElse(null);
        if(product==null) { String response=mvc.perform(post("/api/products").header("Authorization","Bearer "+owner.token()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(productRequest())))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(); product=json.readValue(json.readTree(response).path("data").toString(),Product.class); }
        mvc.perform(put("/api/products/"+product.getId()).header("Authorization","Bearer "+other.token()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(productRequest())))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test void publishAndReadProductDetail() throws Exception {
        AuthResponse seller=register("seller-user");
        String response=mvc.perform(post("/api/products").header("Authorization","Bearer "+seller.token()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(productRequest())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("ON_SALE")).andReturn().getResponse().getContentAsString();
        long id=json.readTree(response).path("data").path("id").asLong();
        mvc.perform(get("/api/products/"+id).header("Authorization","Bearer "+seller.token())).andExpect(status().isOk()).andExpect(jsonPath("$.data.title").value("Desk lamp")).andExpect(jsonPath("$.data.sellerNickname").value("seller-user")).andExpect(jsonPath("$.data.sellerCreditScore").value(100));
    }
    @Test void concurrentOrderCreationDoesNotOversell() throws Exception {
        AuthResponse seller=register("race-seller"), buyer1=register("race-buyer1"), buyer2=register("race-buyer2"); Product product=createProduct(seller,1);
        CountDownLatch ready=new CountDownLatch(2), start=new CountDownLatch(1); var pool=Executors.newFixedThreadPool(2);
        var first=pool.submit(()->tryOrder(buyer1,product.getId(),ready,start)); var second=pool.submit(()->tryOrder(buyer2,product.getId(),ready,start));
        ready.await(5,TimeUnit.SECONDS); start.countDown(); int successes=(first.get(10,TimeUnit.SECONDS)?1:0)+(second.get(10,TimeUnit.SECONDS)?1:0); pool.shutdownNow();
        org.junit.jupiter.api.Assertions.assertEquals(1,successes); org.junit.jupiter.api.Assertions.assertEquals(0,products.selectById(product.getId()).getStock());
    }
    @Test void paymentCallbackIsIdempotent() throws Exception {
        AuthResponse seller=register("pay-seller"), buyer=register("pay-buyer"); Product product=createProduct(seller,1); long orderId=createOrder(buyer,product);
        String callback=json.writeValueAsString(Map.of("orderId",orderId,"paymentSerialNo","serial-1","amount",35.00));
        mvc.perform(post("/api/orders/pay-callback").header("Authorization","Bearer "+buyer.token()).contentType(MediaType.APPLICATION_JSON).content(callback)).andExpect(status().isOk());
        mvc.perform(post("/api/orders/pay-callback").header("Authorization","Bearer "+buyer.token()).contentType(MediaType.APPLICATION_JSON).content(callback)).andExpect(status().isOk());
        org.junit.jupiter.api.Assertions.assertEquals("PAID",orders.selectById(orderId).getStatus());
    }
    @Test void timeoutCancellationReleasesStockAndIgnoresPaidOrders() throws Exception {
        AuthResponse seller=register("timeout-seller"), buyer=register("timeout-buyer"); Product product=createProduct(seller,1); long id=createOrder(buyer,product);
        org.junit.jupiter.api.Assertions.assertTrue(orderService.closeTimedOut(id)); org.junit.jupiter.api.Assertions.assertEquals("CANCELLED",orders.selectById(id).getStatus());
        org.junit.jupiter.api.Assertions.assertEquals(1,products.selectById(product.getId()).getStock());
        Product paidProduct=createProduct(seller,1); long paidId=createOrder(buyer,paidProduct); orderService.payCallback(paidId,"paid-serial",new BigDecimal("35.00"));
        org.junit.jupiter.api.Assertions.assertFalse(orderService.closeTimedOut(paidId)); org.junit.jupiter.api.Assertions.assertEquals(0,products.selectById(paidProduct.getId()).getStock());
    }
    @Test void buyerCanCancelPendingOrderAndStockIsReleased() throws Exception {
        AuthResponse seller=register("cancel-seller"), buyer=register("cancel-buyer"); Product product=createProduct(seller,1); long id=createOrder(buyer,product);
        org.junit.jupiter.api.Assertions.assertEquals(0,products.selectById(product.getId()).getStock());
        mvc.perform(post("/api/orders/"+id+"/cancel").header("Authorization","Bearer "+buyer.token())).andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("CANCELLED"));
        org.junit.jupiter.api.Assertions.assertEquals(1,products.selectById(product.getId()).getStock());
        mvc.perform(post("/api/orders/"+id+"/cancel").header("Authorization","Bearer "+buyer.token())).andExpect(status().isBadRequest());
        org.junit.jupiter.api.Assertions.assertEquals(1,products.selectById(product.getId()).getStock());
    }
    @Test void paidOrderCannotBeCancelled() throws Exception {
        AuthResponse seller=register("cancel-paid-seller"), buyer=register("cancel-paid-buyer"); long id=createOrder(buyer,createProduct(seller,1));
        orderService.payCallback(id,"cancel-paid-serial",new BigDecimal("35.00"));
        mvc.perform(post("/api/orders/"+id+"/cancel").header("Authorization","Bearer "+buyer.token())).andExpect(status().isBadRequest());
    }
    @Test void buyerCannotCancelAnotherUsersOrder() throws Exception {
        AuthResponse seller=register("cancel-owner-seller"), buyer=register("cancel-owner-buyer"), stranger=register("cancel-stranger"); long id=createOrder(buyer,createProduct(seller,1));
        mvc.perform(post("/api/orders/"+id+"/cancel").header("Authorization","Bearer "+stranger.token())).andExpect(status().isForbidden()).andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }
    @Test void myProductsOnlyReturnsCurrentUsersProducts() throws Exception {
        AuthResponse seller=register("mine-products-seller"), other=register("mine-products-other"); Product own=createProduct(seller,1); createProduct(other,1);
        mvc.perform(get("/api/products/mine?page=1&size=100").header("Authorization","Bearer "+seller.token())).andExpect(status().isOk()).andExpect(jsonPath("$.data.records.length()").value(1)).andExpect(jsonPath("$.data.records[0].id").value(own.getId())).andExpect(jsonPath("$.data.records[0].sellerNickname").value("mine-products-seller")).andExpect(jsonPath("$.data.records[0].sellerCreditScore").value(100));
    }
    @Test void productListFavoritesOrdersAndBargainsReturnNicknames() throws Exception {
        AuthResponse seller=register("nickname-seller"), buyer=register("nickname-buyer"); Product product=createProduct(seller,2);
        mvc.perform(get("/api/products?page=1&size=100").header("Authorization","Bearer "+buyer.token())).andExpect(status().isOk()).andExpect(jsonPath("$.data.records[0].sellerNickname").value("nickname-seller")).andExpect(jsonPath("$.data.records[0].sellerCreditScore").value(100));
        mvc.perform(post("/api/favorites/"+product.getId()).header("Authorization","Bearer "+buyer.token())).andExpect(status().isOk());
        mvc.perform(get("/api/favorites/mine").header("Authorization","Bearer "+buyer.token())).andExpect(status().isOk()).andExpect(jsonPath("$.data[0].sellerNickname").value("nickname-seller"));
        long orderId=createOrder(buyer,product);
        mvc.perform(get("/api/orders/mine?page=1&size=100").header("Authorization","Bearer "+buyer.token())).andExpect(status().isOk()).andExpect(jsonPath("$.data.records[0].buyerNickname").value("nickname-buyer")).andExpect(jsonPath("$.data.records[0].sellerNickname").value("nickname-seller"));
        mvc.perform(get("/api/orders/"+orderId).header("Authorization","Bearer "+buyer.token())).andExpect(status().isOk()).andExpect(jsonPath("$.data.buyerNickname").value("nickname-buyer")).andExpect(jsonPath("$.data.sellerNickname").value("nickname-seller"));
        long bargain=createBargain(buyer,product,new BigDecimal("25.00"));
        mvc.perform(get("/api/bargains/sent").header("Authorization","Bearer "+buyer.token())).andExpect(status().isOk()).andExpect(jsonPath("$.data[0].buyerNickname").value("nickname-buyer")).andExpect(jsonPath("$.data[0].sellerNickname").value("nickname-seller"));
        mvc.perform(get("/api/bargains/received").header("Authorization","Bearer "+seller.token())).andExpect(status().isOk()).andExpect(jsonPath("$.data[0].id").value(bargain)).andExpect(jsonPath("$.data[0].buyerNickname").value("nickname-buyer")).andExpect(jsonPath("$.data[0].sellerNickname").value("nickname-seller"));
    }
    @Test void keywordSearchMatchesTitleDescriptionCategoryAndEscapesWildcards() throws Exception {
        AuthResponse seller=register("search-seller"), buyer=register("search-buyer");
        Product title=new Product();title.setSellerId(seller.userId());title.setCategory("书籍");title.setTitle("Java 入门");title.setDescription("编程教材");title.setPrice(new BigDecimal("12.00"));title.setStock(1);title.setStatus("ON_SALE");products.insert(title);
        Product desc=new Product();desc.setSellerId(seller.userId());desc.setCategory("数码");desc.setTitle("便携设备");desc.setDescription("含百分号 % 标记的文本");desc.setPrice(new BigDecimal("15.00"));desc.setStock(1);desc.setStatus("ON_SALE");products.insert(desc);
        mvc.perform(get("/api/products?keyword=Java").header("Authorization","Bearer "+buyer.token())).andExpect(status().isOk()).andExpect(jsonPath("$.data.records.length()").value(1)).andExpect(jsonPath("$.data.records[0].id").value(title.getId()));
        mvc.perform(get("/api/products?keyword=教材").header("Authorization","Bearer "+buyer.token())).andExpect(status().isOk()).andExpect(jsonPath("$.data.records.length()").value(1));
        mvc.perform(get("/api/products?keyword=Java&category=书籍").header("Authorization","Bearer "+buyer.token())).andExpect(status().isOk()).andExpect(jsonPath("$.data.records.length()").value(1));
        mvc.perform(get("/api/products?keyword=Java&category=数码").header("Authorization","Bearer "+buyer.token())).andExpect(status().isOk()).andExpect(jsonPath("$.data.records.length()").value(0));
        mvc.perform(get("/api/products").queryParam("keyword","%").header("Authorization","Bearer "+buyer.token())).andExpect(status().isOk()).andExpect(jsonPath("$.data.records.length()").value(1)).andExpect(jsonPath("$.data.records[0].id").value(desc.getId()));
        mvc.perform(get("/api/products?keyword="+"a".repeat(51)).header("Authorization","Bearer "+buyer.token())).andExpect(status().isBadRequest());
    }

    @Test void lifecycleNotificationsHaveRelationsAndRespectOwnership() throws Exception {
        AuthResponse seller=register("notice-lifecycle-seller"), buyer=register("notice-lifecycle-buyer"), stranger=register("notice-lifecycle-stranger");
        Product p=createProduct(seller,5);
        long bargain=createBargain(buyer,p,new BigDecimal("20.00"));
        assertNotice(seller.userId(),"BARGAIN_OFFER","BARGAIN",bargain,1);
        mvc.perform(post("/api/bargains/"+bargain+"/accept").header("Authorization","Bearer "+seller.token())).andExpect(status().isOk());
        Bargain accepted=bargains.selectById(bargain);
        assertNotice(buyer.userId(),"BARGAIN_ACCEPTED","ORDER",accepted.getOrderId(),1);
        org.junit.jupiter.api.Assertions.assertEquals(0,notifications.selectCount(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Notification>().eq(Notification::getUserId,buyer.userId()).eq(Notification::getType,"ORDER_CREATED")));

        long rejected=createBargain(register("notice-lifecycle-buyer2"),p,new BigDecimal("21.00")); long buyer2=bargains.selectById(rejected).getBuyerId();
        mvc.perform(post("/api/bargains/"+rejected+"/reject").header("Authorization","Bearer "+seller.token())).andExpect(status().isOk());
        assertNotice(buyer2,"BARGAIN_REJECTED","BARGAIN",rejected,1);

        Product direct=createProduct(seller,3);long directId=createOrder(buyer,direct);assertNotice(seller.userId(),"ORDER_CREATED","ORDER",directId,1);
        CurrentUser.set(buyer.userId());try{orderService.payCallback(directId,"notice-pay",new BigDecimal("35.00"));orderService.payCallback(directId,"notice-pay",new BigDecimal("35.00"));}finally{CurrentUser.clear();}
        assertNotice(seller.userId(),"ORDER_PAID","ORDER",directId,1);assertNotice(buyer.userId(),"ORDER_PAID","ORDER",directId,1);

        Product cancelProduct=createProduct(seller,1);long cancelId=createOrder(buyer,cancelProduct);CurrentUser.set(buyer.userId());try{orderService.cancel(cancelId);}finally{CurrentUser.clear();}assertNotice(seller.userId(),"ORDER_CANCELLED","ORDER",cancelId,1);
        Product timeoutProduct=createProduct(seller,1);long timeoutId=createOrder(buyer,timeoutProduct);org.junit.jupiter.api.Assertions.assertTrue(orderService.closeTimedOut(timeoutId));org.junit.jupiter.api.Assertions.assertFalse(orderService.closeTimedOut(timeoutId));assertNotice(seller.userId(),"ORDER_TIMEOUT_CLOSED","ORDER",timeoutId,1);assertNotice(buyer.userId(),"ORDER_TIMEOUT_CLOSED","ORDER",timeoutId,1);

        Product completeProduct=createProduct(seller,1);long completeId=createOrder(buyer,completeProduct);CurrentUser.set(buyer.userId());try{orderService.payCallback(completeId,"notice-complete-pay",new BigDecimal("35.00"));orderService.complete(completeId);}finally{CurrentUser.clear();}assertNotice(seller.userId(),"ORDER_COMPLETED","ORDER",completeId,1);
        mvc.perform(post("/api/orders/"+completeId+"/reviews").header("Authorization","Bearer "+buyer.token()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("score",5,"content","很好")))).andExpect(status().isOk());assertNotice(seller.userId(),"REVIEW_RECEIVED","ORDER",completeId,1);

        Notification owned=notifications.selectOne(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Notification>().eq(Notification::getUserId,seller.userId()).eq(Notification::getType,"BARGAIN_OFFER").eq(Notification::getRelatedId,bargain));
        mvc.perform(get("/api/notifications/mine").header("Authorization","Bearer "+stranger.token())).andExpect(status().isOk()).andExpect(jsonPath("$.data.records[*].id",not(hasItem(owned.getId().intValue()))));
        mvc.perform(post("/api/notifications/"+owned.getId()+"/read").header("Authorization","Bearer "+stranger.token())).andExpect(status().isForbidden());
    }

    private void assertNotice(long userId,String type,String relatedType,long relatedId,long expectedCount){var q=new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Notification>().eq(Notification::getUserId,userId).eq(Notification::getType,type).eq(Notification::getRelatedId,relatedId);org.junit.jupiter.api.Assertions.assertEquals(expectedCount,notifications.selectCount(q));Notification n=notifications.selectOne(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Notification>().eq(Notification::getUserId,userId).eq(Notification::getType,type).eq(Notification::getRelatedId,relatedId));org.junit.jupiter.api.Assertions.assertEquals(relatedType,n.getRelatedType());org.junit.jupiter.api.Assertions.assertEquals(relatedId,n.getRelatedId());}
    @Test void wantBuyListExcludesClosedRequests() throws Exception {
        AuthResponse buyer=register("want-list-buyer");
        String body=mvc.perform(post("/api/want-buys").header("Authorization","Bearer "+buyer.token()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("category","生活用品","keywords","desk","budget",40)))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long id=json.readTree(body).path("data").path("id").asLong();
        mvc.perform(post("/api/want-buys").header("Authorization","Bearer "+buyer.token()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("category","数码","keywords","phone","budget",100)))).andExpect(status().isOk());
        mvc.perform(post("/api/want-buys/"+id+"/close").header("Authorization","Bearer "+buyer.token())).andExpect(status().isOk());
        mvc.perform(get("/api/want-buys?page=1&size=100").header("Authorization","Bearer "+buyer.token())).andExpect(status().isOk()).andExpect(jsonPath("$.data.records[*].id", not(hasItem((int) id)))).andExpect(jsonPath("$.data.records[*].status", everyItem(is("OPEN")))).andExpect(jsonPath("$.data.records[*].id", hasItem(notNullValue())));
    }
    @Test void orderDetailForbiddenToNonParticipant() throws Exception {
        AuthResponse seller=register("private-seller"), buyer=register("private-buyer"), intruder=register("private-intruder"); long id=createOrder(buyer,createProduct(seller,1));
        mvc.perform(get("/api/orders/"+id).header("Authorization","Bearer "+intruder.token())).andExpect(status().isForbidden());
    }
    private boolean tryOrder(AuthResponse buyer,long productId,CountDownLatch ready,CountDownLatch start){ready.countDown();try{start.await();CurrentUser.set(buyer.userId());orderService.create(productId);return true;}catch(RuntimeException expected){return false;}catch(InterruptedException e){Thread.currentThread().interrupt();return false;}finally{CurrentUser.clear();}}
    private Product createProduct(AuthResponse seller,int stock)throws Exception {ProductRequest request=new ProductRequest("生活用品","Desk lamp","Used desk lamp",new BigDecimal("35.00"),stock,null);String body=mvc.perform(post("/api/products").header("Authorization","Bearer "+seller.token()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(request))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();return json.readValue(json.readTree(body).path("data").toString(),Product.class);}
    private long createOrder(AuthResponse buyer,Product product)throws Exception {String body=mvc.perform(post("/api/orders").header("Authorization","Bearer "+buyer.token()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("productId",product.getId())))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();return json.readTree(body).path("data").path("id").asLong();}
    private long createBargain(AuthResponse buyer,Product product,BigDecimal price)throws Exception {String body=mvc.perform(post("/api/bargains").header("Authorization","Bearer "+buyer.token()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("productId",product.getId(),"offerPrice",price)))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();return json.readTree(body).path("data").path("id").asLong();}
    private AuthResponse register(String username) throws Exception {String body=mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("username",username,"password","secret-pass-1","nickname",username))))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();return json.readValue(json.readTree(body).path("data").toString(),AuthResponse.class);}
    private ProductRequest productRequest(){return new ProductRequest("生活用品","Desk lamp","Used desk lamp",new BigDecimal("35.00"),2,null);}
}
