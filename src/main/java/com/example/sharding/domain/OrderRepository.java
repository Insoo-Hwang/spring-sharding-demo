package com.example.sharding.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 평범한 Spring Data JPA 리포지토리.
 *
 * <p>핵심: <b>이 인터페이스는 두 샤딩 방식 모두에서 그대로 재사용된다.</b>
 * 샤딩 로직이 들어 있지 않다. "어느 샤드로 갈지"는
 * <ul>
 *   <li>방식 1 → 호출 전에 ThreadLocal에 샤드를 세팅(RoutingOrderService)</li>
 *   <li>방식 2 → ShardingSphere가 SQL을 가로채 user_id 보고 자동 라우팅</li>
 * </ul>
 * 으로 결정되며, 리포지토리/엔티티 코드는 손대지 않는다.
 */
public interface OrderRepository extends JpaRepository<Order, Long> {

    List<Order> findByUserId(Long userId);
}
