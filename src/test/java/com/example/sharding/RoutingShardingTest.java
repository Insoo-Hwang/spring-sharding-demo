package com.example.sharding;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.sharding.domain.Order;
import com.example.sharding.routing.RoutingOrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * 방식 1(AbstractRoutingDataSource) 통합 테스트.
 * UI 없이도 "올바른 샤드에 저장되고, 같은 계산으로 다시 찾아온다"를 자동 검증한다.
 */
@SpringBootTest(properties = "demo.runner.enabled=false")
@ActiveProfiles("routing")
class RoutingShardingTest {

    @Autowired
    private RoutingOrderService service;

    @Test
    void 저장한_샤드에서_조회되고_userId_홀짝으로_물리분리된다() {
        // given: 짝수 userId 2건(→ shard0), 홀수 userId 3건(→ shard1)
        service.save(new Order(1L, 2L, "even-A"));
        service.save(new Order(2L, 4L, "even-B"));
        service.save(new Order(3L, 1L, "odd-A"));
        service.save(new Order(4L, 3L, "odd-B"));
        service.save(new Order(5L, 7L, "odd-C"));

        // then 1) 저장 때와 동일한 계산으로 같은 샤드에서 정확히 조회된다.
        //         findByUser(2)는 2%2=0 → shard0 한 곳만 조회하므로,
        //         결과가 나온다는 것 자체가 "shard0에 저장됐다"는 증거다.
        assertThat(service.findByUser(2L)).extracting(Order::getProduct).containsExactly("even-A");
        assertThat(service.findByUser(7L)).extracting(Order::getProduct).containsExactly("odd-C");

        // then 2) 물리 샤드별 실제 행 수 — 데이터가 둘로 쪼개져 들어갔다는 증거
        assertThat(service.countOnShard(0)).isEqualTo(2); // 짝수 userId 2,4
        assertThat(service.countOnShard(1)).isEqualTo(3); // 홀수 userId 1,3,7
    }
}
