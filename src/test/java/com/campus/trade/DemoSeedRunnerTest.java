package com.campus.trade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.trade.config.DemoSeedRunner;
import com.campus.trade.entity.Product;
import com.campus.trade.entity.User;
import com.campus.trade.entity.WantBuy;
import com.campus.trade.mapper.ProductMapper;
import com.campus.trade.mapper.UserMapper;
import com.campus.trade.mapper.WantBuyMapper;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.demo-seed.enabled=true",
        "spring.datasource.url=jdbc:h2:mem:demo-seed-test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE"
})
class DemoSeedRunnerTest {
    @Autowired DemoSeedRunner runner;
    @Autowired UserMapper users;
    @Autowired ProductMapper products;
    @Autowired WantBuyMapper wantBuys;
    @Autowired PasswordEncoder passwordEncoder;

    @Test
    void insertsDemoDataAndRerunIsIdempotent() {
        resetDemoProducts();
        User demo1 = users.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername, "demo1"));
        User demo2 = users.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername, "demo2"));
        assertNotNull(demo1);
        assertNotNull(demo2);
        assertTrue(passwordEncoder.matches("123456", demo1.getPasswordHash()));
        assertTrue(passwordEncoder.matches("123456", demo2.getPasswordHash()));

        List<Product> seededProducts = products.selectList(new LambdaQueryWrapper<>());
        List<WantBuy> seededWantBuys = wantBuys.selectList(new LambdaQueryWrapper<>());
        assertEquals(66, seededProducts.size());
        assertEquals(66, seededProducts.stream().map(Product::getTitle).distinct().count());
        assertTrue(seededProducts.stream().allMatch(p -> "ON_SALE".equals(p.getStatus())));
        assertEquals(4, seededWantBuys.size());
        assertTrue(seededWantBuys.stream().allMatch(w -> "OPEN".equals(w.getStatus())));

        runner.run();

        assertEquals(66, products.selectCount(new LambdaQueryWrapper<>()));
        assertEquals(4, wantBuys.selectCount(new LambdaQueryWrapper<>()));
    }

    @Test
    void upgradesExistingSixteenProductsWithoutChangingTheirIds() {
        resetDemoProducts();
        runner.run();
        List<Product> initial = products.selectList(new LambdaQueryWrapper<>());
        assertEquals(66, initial.size());

        Set<String> addedTitles = initial.stream().map(Product::getTitle).collect(Collectors.toSet());
        List<Product> legacyProducts = initial.subList(0, 16);
        Set<Long> legacyIds = legacyProducts.stream().map(Product::getId).collect(Collectors.toSet());
        Set<String> legacyTitles = legacyProducts.stream().map(Product::getTitle).collect(Collectors.toSet());
        for (Product product : initial) {
            if (!legacyTitles.contains(product.getTitle())) {
                products.deleteById(product.getId());
            }
        }
        assertEquals(16, products.selectCount(new LambdaQueryWrapper<>()));

        runner.run();

        List<Product> upgraded = products.selectList(new LambdaQueryWrapper<>());
        assertEquals(66, upgraded.size());
        assertEquals(66, addedTitles.size());
        assertTrue(upgraded.stream().filter(p -> legacyTitles.contains(p.getTitle()))
                .allMatch(p -> legacyIds.contains(p.getId())));
    }

    private void resetDemoProducts() {
        User demo1 = users.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername, "demo1"));
        User demo2 = users.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername, "demo2"));
        if (demo1 != null && demo2 != null) {
            products.delete(new LambdaQueryWrapper<Product>().in(Product::getSellerId, demo1.getId(), demo2.getId()));
        }
        runner.run();
    }
}
