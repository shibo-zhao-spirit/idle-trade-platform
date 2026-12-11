package com.campus.trade.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.trade.entity.Product;
import com.campus.trade.entity.User;
import com.campus.trade.entity.WantBuy;
import com.campus.trade.mapper.ProductMapper;
import com.campus.trade.mapper.UserMapper;
import com.campus.trade.mapper.WantBuyMapper;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "app.demo-seed", name = "enabled", havingValue = "true", matchIfMissing = true)
public class DemoSeedRunner implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoSeedRunner.class);
    private final UserMapper users;
    private final ProductMapper products;
    private final WantBuyMapper wantBuys;
    private final PasswordEncoder passwordEncoder;

    public DemoSeedRunner(UserMapper users, ProductMapper products, WantBuyMapper wantBuys, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.products = products;
        this.wantBuys = wantBuys;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        try {
            seed();
        } catch (Exception e) {
            // 演示数据不是应用核心功能，初始化失败时记录醒目错误并让服务继续启动。
            log.error("DEMO SEED FAILED; application will continue without guaranteed demo data", e);
        }
    }

    private void seed() {
        User seller = findOrCreateUser("demo1", "演示卖家小林");
        User buyer = findOrCreateUser("demo2", "演示买家小周");

        if (products.selectCount(new LambdaQueryWrapper<>()) == 0) {
            List<Product> examples = List.of(
                    product(seller.getId(), "教材书籍", "高等数学（同济第七版）", "35.00", 2, "九成新，重点章节有少量笔记，适合期末复习。"),
                    product(seller.getId(), "教材书籍", "Java 编程思想", "58.00", 1, "八成新，书页完整，毕业出清。"),
                    product(seller.getId(), "数码电子", "蓝牙降噪耳机", "199.00", 1, "九成新，耳罩已清洁，附充电线。"),
                    product(seller.getId(), "生活用品", "宿舍 LED 台灯", "39.00", 2, "仅拆封使用一个学期，亮度可调，功能正常。"),
                    product(seller.getId(), "运动户外", "26 寸通勤自行车", "380.00", 1, "正常骑行，车胎和刹车刚检查，毕业出清。"),
                    product(seller.getId(), "数码电子", "87 键机械键盘", "168.00", 1, "九成新，青轴，键帽已清洁，带原装线。"),
                    product(seller.getId(), "数码电子", "24 寸显示器", "520.00", 1, "自用两年无坏点，含电源线和 HDMI 线。"),
                    product(seller.getId(), "服饰鞋包", "冬季羽绒服", "120.00", 1, "八成新，尺码 M，已洗护，毕业出清。"),
                    product(buyer.getId(), "运动户外", "室内训练篮球", "45.00", 1, "九成新，只在室内场地使用，气压正常。"),
                    product(buyer.getId(), "生活用品", "宿舍床下收纳箱", "18.00", 3, "使用半年，箱体完好，搬宿舍转出。"),
                    product(buyer.getId(), "文具办公", "科学函数计算器", "65.00", 1, "九成新，考试后闲置，按键和显示正常。"),
                    product(buyer.getId(), "教材书籍", "考研数学复习资料", "28.00", 1, "含真题和复习笔记，部分页有标注。"),
                    product(buyer.getId(), "数码电子", "无线鼠标", "49.00", 2, "仅拆封使用两周，接收器齐全，连接正常。"),
                    product(buyer.getId(), "服饰鞋包", "双肩书包", "75.00", 1, "八成新，拉链完好，容量适合日常上课。"),
                    product(buyer.getId(), "生活用品", "宿舍静音电风扇", "55.00", 1, "九成新，三档风速正常，附底座。"),
                    product(buyer.getId(), "运动户外", "加厚瑜伽垫", "32.00", 2, "使用次数少，表面已清洁，收纳带齐全。")
            );
            examples.forEach(products::insert);
            log.info("DEMO SEED: inserted {} example products", examples.size());
        } else {
            log.info("DEMO SEED: skipped products because product table is not empty");
        }

        if (wantBuys.selectCount(new LambdaQueryWrapper<>()) == 0) {
            List<WantBuy> examples = List.of(
                    wantBuy(buyer.getId(), "数码电子", "求购二手显示器，尺寸 23 至 27 寸，功能正常即可", "600.00"),
                    wantBuy(buyer.getId(), "教材书籍", "求购高等数学同济版教材，版本不限，预算内优先", "50.00"),
                    wantBuy(seller.getId(), "生活用品", "求购宿舍用小型电风扇，噪音低、配件齐全", "80.00"),
                    wantBuy(seller.getId(), "运动户外", "求购适合日常通勤的二手自行车，车况良好", "450.00")
            );
            examples.forEach(wantBuys::insert);
            log.info("DEMO SEED: inserted {} example want-buy requests", examples.size());
        } else {
            log.info("DEMO SEED: skipped want-buys because want_buy table is not empty");
        }
    }

    private User findOrCreateUser(String username, String nickname) {
        User existing = users.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername, username));
        if (existing != null) {
            log.info("DEMO SEED: reused existing account {} (id={}); password and profile left unchanged", username, existing.getId());
            return existing;
        }
        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode("123456"));
        user.setNickname(nickname);
        user.setCreditScore(100);
        users.insert(user);
        log.info("DEMO SEED: inserted account {} (id={})", username, user.getId());
        return user;
    }

    private static Product product(Long sellerId, String category, String title, String price, int stock, String description) {
        Product p = new Product();
        p.setSellerId(sellerId); p.setCategory(category); p.setTitle(title); p.setDescription(description);
        p.setPrice(new BigDecimal(price)); p.setStock(stock); p.setStatus("ON_SALE");
        return p;
    }

    private static WantBuy wantBuy(Long buyerId, String category, String keywords, String budget) {
        WantBuy w = new WantBuy();
        w.setBuyerId(buyerId); w.setCategory(category); w.setKeywords(keywords); w.setBudget(new BigDecimal(budget));
        w.setStatus("OPEN"); w.setCreatedAt(LocalDateTime.now());
        return w;
    }
}
