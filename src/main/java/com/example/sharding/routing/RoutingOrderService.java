package com.example.sharding.routing;

import com.example.sharding.domain.Order;
import com.example.sharding.domain.OrderRepository;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * 방식 1의 핵심: DB 작업 <b>직전에</b> 샤드 키로 샤드를 계산해 ThreadLocal에 심고,
 * 작업 후 반드시 정리한다.
 *
 * <p>리포지토리 호출 자체는 평범하다 — 라우팅은 {@link ShardingRoutingDataSource}가
 * 알아서 처리한다. 다만 "언제 어떤 샤드인지"를 알려주는 책임이 이 서비스에 있다.
 */
@Service
@Profile("routing")
public class RoutingOrderService {

    private final OrderRepository orderRepository;
    private final ShardResolver shardResolver;

    public RoutingOrderService(OrderRepository orderRepository, ShardResolver shardResolver) {
        this.orderRepository = orderRepository;
        this.shardResolver = shardResolver;
    }

    public Order save(Order order) {
        ShardContext.set(shardResolver.resolve(order.getUserId())); // ① 샤드 결정
        try {
            return orderRepository.save(order);                     // ② 그 샤드에 INSERT
        } finally {
            ShardContext.clear();                                   // ③ 반드시 정리
        }
    }

    public List<Order> findByUser(long userId) {
        ShardContext.set(shardResolver.resolve(userId));            // 저장 때와 동일 계산 → 같은 샤드
        try {
            return orderRepository.findByUserId(userId);
        } finally {
            ShardContext.clear();
        }
    }

    /** 검증용: 특정 물리 샤드에 직접 들어가 행 수를 센다. */
    public long countOnShard(int shardId) {
        ShardContext.set(shardId);
        try {
            return orderRepository.count();
        } finally {
            ShardContext.clear();
        }
    }
}
