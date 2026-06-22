package com.example.sharding;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.sharding.domain.Order;
import com.example.sharding.shardingsphere.ShardingSphereOrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * 방식 2(ShardingSphere-JDBC) 통합 테스트.
 * 서비스에 샤딩 코드가 한 줄도 없는데도 자동 라우팅되고,
 * 샤드 키 없는 조회(findAll)는 모든 샤드를 합쳐 돌려주는지 검증한다.
 */
@SpringBootTest(properties = "demo.runner.enabled=false")
@ActiveProfiles("shardingsphere")
class ShardingSphereShardingTest {

    @Autowired
    private ShardingSphereOrderService service;

    @Test
    void 샤딩코드없이_자동라우팅되고_findAll은_모든샤드를_합친다() {
        service.save(new Order(1L, 2L, "even-A"));
        service.save(new Order(2L, 4L, "even-B"));
        service.save(new Order(3L, 1L, "odd-A"));
        service.save(new Order(4L, 3L, "odd-B"));
        service.save(new Order(5L, 7L, "odd-C"));

        // 샤드 키 있는 조회: WHERE user_id=? → 단일 샤드로만 라우팅, 정확히 조회
        assertThat(service.findByUser(2L)).extracting(Order::getProduct).containsExactly("even-A");
        assertThat(service.findByUser(7L)).extracting(Order::getProduct).containsExactly("odd-C");

        // 샤드 키 없는 조회: 모든 샤드에 흩뿌린 뒤(scatter) 합침(gather)
        assertThat(service.findAll()).hasSize(5);
    }
}
