package com.example.sharding.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

/**
 * 주문 엔티티. {@code userId}가 샤드 키(shard key)다.
 *
 * <p>ID는 애플리케이션이 직접 채번한다(분산 환경에서 auto-increment를 쓰면
 * 샤드마다 1,2,3... 이 겹쳐 ID가 충돌하기 때문). 두 방식 모두 동일하게 사용한다.
 *
 * <p>{@link Persistable}을 구현해 {@code isNew()}를 true로 고정함으로써
 * Spring Data의 save()가 "select 후 update(merge)"가 아니라 곧장 INSERT(persist)를
 * 수행하게 한다. (로그가 깔끔해져 라우팅 동작을 관찰하기 쉽다)
 */
@Entity
@Table(name = "orders")
public class Order implements Persistable<Long> {

    @Id
    private Long id;

    private Long userId;

    private String product;

    @Transient
    private boolean isNew = true;

    protected Order() {
        // JPA 기본 생성자
    }

    public Order(Long id, Long userId, String product) {
        this.id = id;
        this.userId = userId;
        this.product = product;
    }

    @PostPersist
    @PostLoad
    void markNotNew() {
        this.isNew = false;
    }

    @Override
    public Long getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    public Long getUserId() {
        return userId;
    }

    public String getProduct() {
        return product;
    }

    @Override
    public String toString() {
        return "Order{id=" + id + ", userId=" + userId + ", product='" + product + "'}";
    }
}
