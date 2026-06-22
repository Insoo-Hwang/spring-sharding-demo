package com.example.sharding.demo;

import com.example.sharding.domain.Order;
import com.example.sharding.routing.RoutingOrderService;
import com.example.sharding.routing.ShardResolver;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * 방식 1(routing 프로파일) 실행 데모.
 * 여러 유저의 주문을 저장한 뒤, (1) 조회가 같은 샤드를 찾아오는지,
 * (2) 데이터가 두 물리 샤드에 실제로 나뉘어 들어갔는지 출력한다.
 */
@Component
@Profile("routing")
// 데모 출력용. @SpringBootTest 시엔 demo.runner.enabled=false 로 꺼서 테스트 DB 오염을 막는다.
@ConditionalOnProperty(prefix = "demo.runner", name = "enabled", havingValue = "true", matchIfMissing = true)
public class RoutingDemoRunner implements CommandLineRunner {

    private static final long[] USER_IDS = {1, 2, 3, 4, 7, 10};

    private final RoutingOrderService service;
    private final AtomicLong idSeq = new AtomicLong(1000); // 앱이 직접 채번하는 주문 ID

    public RoutingDemoRunner(RoutingOrderService service) {
        this.service = service;
    }

    @Override
    public void run(String... args) {
        line();
        System.out.println("  방식 1: AbstractRoutingDataSource (userId % " + ShardResolver.SHARD_COUNT + ")");
        line();

        System.out.println("\n[저장] 각 주문을 userId로 계산한 샤드에 INSERT");
        for (long userId : USER_IDS) {
            Order saved = service.save(new Order(idSeq.incrementAndGet(), userId, "product-" + userId));
            System.out.printf("  saved %s  → shard %d%n", saved, userId % ShardResolver.SHARD_COUNT);
        }

        System.out.println("\n[조회] 저장 때와 같은 계산 → 같은 샤드에서 정확히 조회됨");
        for (long userId : USER_IDS) {
            List<Order> orders = service.findByUser(userId);
            System.out.printf("  userId=%d (shard %d) → %d건  %s%n",
                    userId, userId % ShardResolver.SHARD_COUNT, orders.size(), orders);
        }

        System.out.println("\n[검증] 물리 샤드별 실제 행 수 (데이터가 분산 저장됐다는 증거)");
        System.out.printf("  shard0 = %d건  (userId 짝수: 2,4,10)%n", service.countOnShard(0));
        System.out.printf("  shard1 = %d건  (userId 홀수: 1,3,7)%n", service.countOnShard(1));
        line();
    }

    private void line() {
        System.out.println("==================================================================");
    }
}
