package com.example.sharding.demo;

import com.example.sharding.domain.Order;
import com.example.sharding.shardingsphere.ShardingSphereOrderService;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * 방식 2(shardingsphere 프로파일) 실행 데모.
 *
 * <p>콘솔에 ShardingSphere의 실제 라우팅 로그(Actual SQL: ds0 ... / ds1 ...)가 함께 찍힌다.
 * (sharding.yaml 의 {@code props.sql-show: true} 덕분) → 같은 코드인데도 user_id에 따라
 * 서로 다른 ds로 SQL이 나가는 것을 눈으로 확인할 수 있다.
 */
@Component
@Profile("shardingsphere")
// 데모 출력용. @SpringBootTest 시엔 demo.runner.enabled=false 로 꺼서 테스트 DB 오염을 막는다.
@ConditionalOnProperty(prefix = "demo.runner", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ShardingSphereDemoRunner implements CommandLineRunner {

    private static final long[] USER_IDS = {1, 2, 3, 4, 7, 10};

    private final ShardingSphereOrderService service;
    private final AtomicLong idSeq = new AtomicLong(2000);

    public ShardingSphereDemoRunner(ShardingSphereOrderService service) {
        this.service = service;
    }

    @Override
    public void run(String... args) {
        line();
        System.out.println("  방식 2: Apache ShardingSphere-JDBC (MOD, sharding-count=2)");
        System.out.println("  아래 'Actual SQL:' 로그에서 ds0/ds1 라우팅을 확인하세요");
        line();

        System.out.println("\n[저장] 서비스 코드엔 샤딩 로직이 없다 — SS가 user_id 보고 자동 라우팅");
        for (long userId : USER_IDS) {
            service.save(new Order(idSeq.incrementAndGet(), userId, "product-" + userId));
        }

        System.out.println("\n[샤드 키 있는 조회] WHERE user_id=? → 단일 샤드로만 라우팅");
        for (long userId : USER_IDS) {
            List<Order> orders = service.findByUser(userId);
            System.out.printf("  userId=%d → %d건  %s%n", userId, orders.size(), orders);
        }

        System.out.println("\n[샤드 키 없는 조회] findAll() → 모든 샤드에 흩뿌린 뒤(scatter) 합침(gather)");
        List<Order> all = service.findAll();
        System.out.printf("  total = %d건%n", all.size());
        line();
    }

    private void line() {
        System.out.println("==================================================================");
    }
}
