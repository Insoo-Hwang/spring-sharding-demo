package com.example.sharding.routing;

import org.springframework.jdbc.datasource.lookup.AbstractRoutingDataSource;

/**
 * Spring이 기본 제공하는 {@link AbstractRoutingDataSource}를 확장한 라우팅 DataSource.
 *
 * <p>JPA/JdbcTemplate이 커넥션을 요청할 때마다 Spring이
 * {@link #determineCurrentLookupKey()}를 호출한다. 여기서 반환한 키(0 또는 1)로
 * 미리 등록해 둔 실제 DataSource(shard0/shard1) 중 하나를 골라 커넥션을 내준다.
 *
 * <p>즉 "쿼리가 나가기 직전에 목적지 DB를 바꿔치기"하는 지점이다.
 */
public class ShardingRoutingDataSource extends AbstractRoutingDataSource {

    @Override
    protected Object determineCurrentLookupKey() {
        return ShardContext.get();
    }
}
