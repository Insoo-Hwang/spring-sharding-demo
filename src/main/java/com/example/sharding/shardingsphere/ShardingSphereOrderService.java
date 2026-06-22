package com.example.sharding.shardingsphere;

import com.example.sharding.domain.Order;
import com.example.sharding.domain.OrderRepository;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * 방식 2의 핵심: <b>샤딩 코드가 한 줄도 없다.</b>
 *
 * <p>ShardingSphere-JDBC가 JDBC 계층에서 SQL을 가로채(user_id를 보고) 자동으로
 * 올바른 샤드로 라우팅하고, 멀티 샤드 조회는 결과까지 합쳐준다. 따라서 서비스는
 * 그냥 평범하게 리포지토리를 호출하기만 하면 된다.
 *
 * <p>방식 1의 {@code RoutingOrderService}와 비교해 보면 차이가 분명하다 —
 * ShardContext.set/clear 가 사라졌다.
 */
@Service
@Profile("shardingsphere")
public class ShardingSphereOrderService {

    private final OrderRepository orderRepository;

    public ShardingSphereOrderService(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    public Order save(Order order) {
        return orderRepository.save(order);
    }

    public List<Order> findByUser(long userId) {
        return orderRepository.findByUserId(userId);
    }

    /** 샤드 키 없는 전체 조회 — ShardingSphere가 모든 샤드에 흩뿌리고(scatter) 결과를 합친다(gather). */
    public List<Order> findAll() {
        return orderRepository.findAll();
    }
}
