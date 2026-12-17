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
import java.util.ArrayList;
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
                    product(buyer.getId(), "运动户外", "加厚瑜伽垫", "32.00", 2, "使用次数少，表面已清洁，收纳带齐全。"),
                    product(seller.getId(), "教材书籍", "大学英语四级词汇书", "18.00", 2, "八成新，重点词汇有少量标记，校内面交。"),
                    product(buyer.getId(), "教材书籍", "线性代数学习指导", "22.00", 1, "九成新，书页整洁无缺页，宿舍自提。"),
                    product(seller.getId(), "教材书籍", "大学物理实验报告册", "12.00", 3, "未填写的空白册，封面轻微使用痕迹，校内面交。"),
                    product(buyer.getId(), "教材书籍", "计算机网络自顶向下方法", "46.00", 1, "八成新，少量划线，毕业出清。"),
                    product(seller.getId(), "教材书籍", "数据结构课程笔记", "16.00", 2, "自整理复习笔记，内容清晰，图书馆门口面交。"),
                    product(buyer.getId(), "教材书籍", "概率论与数理统计教材", "30.00", 1, "九成新，书角轻微磨损，宿舍自提。"),
                    product(seller.getId(), "教材书籍", "考研英语真题解析", "38.00", 1, "八成新，部分题目有笔记，毕业出清。"),
                    product(buyer.getId(), "教材书籍", "大学化学基础教材", "24.00", 2, "七成新，少量重点标注，校内面交。"),
                    product(seller.getId(), "教材书籍", "操作系统课程教材", "42.00", 1, "九成新，内页完整，宿舍自提。"),
                    product(buyer.getId(), "教材书籍", "经济学原理课堂用书", "35.00", 1, "八成新，封面有姓名贴可撕，校内面交。"),
                    product(seller.getId(), "数码电子", "USB-C 多口扩展坞", "89.00", 1, "九成新，接口功能正常，附收纳袋，宿舍自提。"),
                    product(buyer.getId(), "数码电子", "便携蓝牙音箱", "79.00", 2, "八成新，续航正常，适合宿舍使用，校内面交。"),
                    product(seller.getId(), "数码电子", "罗技有线游戏鼠标", "55.00", 1, "九成新，按键滚轮正常，毕业出清。"),
                    product(buyer.getId(), "数码电子", "手机三脚架自拍杆", "35.00", 2, "使用次数少，夹持稳固，校内面交。"),
                    product(seller.getId(), "数码电子", "移动硬盘 1TB", "260.00", 1, "八成新，已格式化，读写正常，宿舍自提。"),
                    product(buyer.getId(), "数码电子", "智能手环运动版", "118.00", 1, "九成新，屏幕无划痕，含充电线，校内面交。"),
                    product(seller.getId(), "数码电子", "笔记本电脑散热支架", "42.00", 3, "八成新，折叠结构完好，宿舍自提。"),
                    product(buyer.getId(), "数码电子", "安卓手机快充头 33W", "28.00", 2, "原装正品，使用半年，充电正常，校内面交。"),
                    product(seller.getId(), "数码电子", "无线蓝牙键盘", "72.00", 1, "九成新，键位无故障，附接收器，毕业出清。"),
                    product(buyer.getId(), "数码电子", "笔记本电脑内胆包", "32.00", 1, "八成新，适配 14 寸电脑，拉链顺滑，校内面交。"),
                    product(buyer.getId(), "生活用品", "宿舍折叠晾衣架", "48.00", 1, "八成新，关节牢固，毕业出清。"),
                    product(seller.getId(), "生活用品", "电热水壶 1.5L", "45.00", 1, "九成新，烧水正常，已清洁，校内面交。"),
                    product(buyer.getId(), "生活用品", "收纳衣物真空压缩袋", "15.00", 3, "剩余未使用套装，宿舍搬迁转出。"),
                    product(seller.getId(), "生活用品", "宿舍床头夹式阅读灯", "22.00", 2, "八成新，夹子稳固，亮度可调，宿舍自提。"),
                    product(buyer.getId(), "生活用品", "简易衣帽挂钩架", "19.00", 1, "九成新，免打孔款，配件齐全，校内面交。"),
                    product(seller.getId(), "生活用品", "小型加湿器", "36.00", 1, "使用一个冬季，出雾正常，已清洗，毕业出清。"),
                    product(seller.getId(), "生活用品", "保温饭盒双层款", "30.00", 1, "九成新，无漏水，配勺子，校内面交。"),
                    product(buyer.getId(), "生活用品", "床上小桌板", "27.00", 1, "八成新，桌腿稳固，宿舍自提。"),
                    product(seller.getId(), "生活用品", "旅行收纳洗漱包", "16.00", 2, "九成新，拉链正常，毕业出清。"),
                    product(buyer.getId(), "生活用品", "宿舍插线板 3 米", "25.00", 1, "正规品牌，功能正常，无破损，校内面交。"),
                    product(seller.getId(), "运动户外", "羽毛球拍一对", "68.00", 1, "八成新，拍线完好，附球拍袋，校内面交。"),
                    product(buyer.getId(), "运动户外", "可调节哑铃一对", "128.00", 1, "九成新，配重片齐全，宿舍楼下自提。"),
                    product(seller.getId(), "运动户外", "露营折叠椅", "58.00", 2, "八成新，承重正常，收纳袋齐全，毕业出清。"),
                    product(buyer.getId(), "运动户外", "足球训练用球", "52.00", 1, "九成新，气压正常，校内面交。"),
                    product(seller.getId(), "运动户外", "瑜伽拉力带套装", "20.00", 3, "使用次数少，弹力正常，宿舍自提。"),
                    product(buyer.getId(), "运动户外", "骑行头盔", "75.00", 1, "八成新，内衬干净，尺码可调，校内面交。"),
                    product(seller.getId(), "运动户外", "跳绳计数款", "18.00", 2, "九成新，计数功能正常，毕业出清。"),
                    product(buyer.getId(), "运动户外", "露营野餐防潮垫", "46.00", 1, "八成新，无破损，清洁后收纳，校内面交。"),
                    product(seller.getId(), "运动户外", "篮球护膝一对", "26.00", 1, "使用一个学期，弹性良好，宿舍自提。"),
                    product(buyer.getId(), "运动户外", "网球拍含拍套", "92.00", 1, "九成新，拍框无裂纹，毕业出清。"),
                    product(seller.getId(), "服饰鞋包", "帆布通勤鞋 42 码", "58.00", 1, "八成新，鞋底纹路清晰，已清洁，校内面交。"),
                    product(buyer.getId(), "服饰鞋包", "轻便防水双肩包", "88.00", 1, "九成新，内衬干净，拉链正常，宿舍自提。"),
                    product(seller.getId(), "服饰鞋包", "秋季针织开衫", "45.00", 2, "八成新，尺码 L，已洗护，毕业出清。"),
                    product(buyer.getId(), "服饰鞋包", "运动速干外套", "68.00", 1, "九成新，尺码 M，拉链完好，校内面交。"),
                    product(seller.getId(), "服饰鞋包", "简约斜挎小包", "32.00", 1, "八成新，肩带可调，适合日常通勤，宿舍自提。"),
                    product(buyer.getId(), "服饰鞋包", "冬季围巾帽子套装", "25.00", 2, "九成新，已清洗，毕业出清。"),
                    product(seller.getId(), "文具办公", "A4 便携打印机", "320.00", 1, "八成新，打印功能正常，附电源线，校内面交。"),
                    product(buyer.getId(), "文具办公", "桌面文件收纳架", "28.00", 2, "九成新，结构完整，宿舍自提。"),
                    product(seller.getId(), "文具办公", "活页笔记本与替芯套装", "20.00", 3, "未用完的替芯一并赠送，毕业出清。"),
                    product(buyer.getId(), "文具办公", "无线演示翻页笔", "48.00", 1, "九成新，接收器齐全，按键正常，校内面交。")
            );
        // 只检查两个演示账号名下的标题，避免用户自建商品阻止补种；演示账号内标题唯一可保证升级幂等。
        java.util.Map<String, Product> existingByTitle = new java.util.HashMap<>();
        products.selectList(new LambdaQueryWrapper<Product>()
                        .in(Product::getSellerId, seller.getId(), buyer.getId()))
                .forEach(p -> existingByTitle.putIfAbsent(p.getTitle(), p));
        int insertedProducts = 0;
        for (Product example : examples) {
            Product existing = existingByTitle.get(example.getTitle());
            if (existing == null) {
                products.insert(example);
                existingByTitle.put(example.getTitle(), example);
                insertedProducts++;
            } else if (existing.getImageUrl() == null || existing.getImageUrl().isBlank()) {
                // 存量演示商品补演示图（前端静态资源，来源见 frontend/public/demo-images/credits.json）
                existing.setImageUrl(example.getImageUrl());
                products.updateById(existing);
            }
        }
        log.info("DEMO SEED: inserted {} missing example products ({} configured)", insertedProducts, examples.size());

        if (wantBuys.selectCount(new LambdaQueryWrapper<>()) == 0) {
            List<WantBuy> wantBuyExamples = List.of(
                    wantBuy(buyer.getId(), "数码电子", "求购二手显示器，尺寸 23 至 27 寸，功能正常即可", "600.00"),
                    wantBuy(buyer.getId(), "教材书籍", "求购高等数学同济版教材，版本不限，预算内优先", "50.00"),
                    wantBuy(seller.getId(), "生活用品", "求购宿舍用小型电风扇，噪音低、配件齐全", "80.00"),
                    wantBuy(seller.getId(), "运动户外", "求购适合日常通勤的二手自行车，车况良好", "450.00")
            );
            wantBuyExamples.forEach(wantBuys::insert);
            log.info("DEMO SEED: inserted {} example want-buy requests", wantBuyExamples.size());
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
        p.setImageUrl(demoImage(title, category));
        return p;
    }

    // 演示图：frontend/public/demo-images/*.jpg（Openverse CC 可商用图，出处见 credits.json）
    private static String demoImage(String title, String category) {
        String[][] rules = {
            {"耳机", "headphones"}, {"键盘", "keyboard"}, {"显示器", "monitor"}, {"鼠标", "mouse"},
            {"音箱", "speaker"}, {"三脚架", "tripod"}, {"硬盘", "hard-drive"}, {"手环", "smartwatch"},
            {"散热支架", "laptop-stand"}, {"快充头", "charger"}, {"内胆包", "laptop-bag"}, {"扩展坞", "usb-hub"},
            {"台灯", "desk-lamp"}, {"阅读灯", "reading-light"}, {"自行车", "bicycle"}, {"篮球护膝", "knee-pad"},
            {"篮球", "basketball"}, {"足球", "football"}, {"羽毛球", "badminton"}, {"网球", "tennis"},
            {"哑铃", "dumbbell"}, {"瑜伽垫", "yoga-mat"}, {"拉力带", "resistance-band"}, {"头盔", "helmet"},
            {"跳绳", "jump-rope"}, {"折叠椅", "camping-chair"}, {"防潮垫", "picnic-mat"},
            {"收纳箱", "storage-box"}, {"压缩袋", "vacuum-bag"}, {"晾衣架", "clothes-rack"}, {"挂钩", "hook-rack"},
            {"电热水壶", "kettle"}, {"加湿器", "humidifier"}, {"饭盒", "lunch-box"}, {"小桌板", "bed-table"},
            {"洗漱包", "toiletry-bag"}, {"插线板", "power-strip"}, {"电风扇", "fan"},
            {"羽绒服", "winter-coat"}, {"外套", "winter-coat"}, {"开衫", "sweater"}, {"围巾", "scarf"},
            {"帆布", "sneakers"}, {"斜挎", "crossbody-bag"}, {"书包", "backpack"}, {"双肩包", "backpack"},
            {"计算器", "calculator"}, {"打印机", "printer"}, {"收纳架", "desk-organizer"},
            {"笔记本", "notebook"}, {"翻页笔", "presentation-remote"},
            {"笔记", "notebook"}, {"真题", "book-open"}, {"词汇", "book-open"}
        };
        for (String[] rule : rules) {
            if (title.contains(rule[0])) return "/demo-images/" + rule[1] + ".jpg";
        }
        return switch (category) {
            case "教材书籍" -> "/demo-images/books.jpg";
            case "数码电子" -> "/demo-images/keyboard.jpg";
            case "运动户外" -> "/demo-images/basketball.jpg";
            case "服饰鞋包" -> "/demo-images/backpack.jpg";
            case "文具办公" -> "/demo-images/notebook.jpg";
            default -> "/demo-images/storage-box.jpg";
        };
    }

    private static WantBuy wantBuy(Long buyerId, String category, String keywords, String budget) {
        WantBuy w = new WantBuy();
        w.setBuyerId(buyerId); w.setCategory(category); w.setKeywords(keywords); w.setBudget(new BigDecimal(budget));
        w.setStatus("OPEN"); w.setCreatedAt(LocalDateTime.now());
        return w;
    }
}
