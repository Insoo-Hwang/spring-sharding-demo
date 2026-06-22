package com.example.sharding.routing;

import com.zaxxer.hikari.HikariDataSource;
import java.util.HashMap;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

/**
 * 방식 1 설정: 물리 샤드 2개(shard0, shard1)를 만들고,
 * 그 앞에 라우팅 DataSource를 @Primary로 세운다.
 *
 * <p>JPA는 @Primary인 routingDataSource 하나만 바라본다. 실제로 어느 물리 DB로
 * 갈지는 {@link ShardingRoutingDataSource}가 런타임에 결정한다.
 *
 * <p>{@code @Profile("routing")}이 붙어 있어 routing 프로파일일 때만 활성화된다.
 */
@Configuration
@Profile("routing")
public class RoutingDataSourceConfig {

    @Bean
    public DataSource shard0() {
        return createH2DataSource("shard0");
    }

    @Bean
    public DataSource shard1() {
        return createH2DataSource("shard1");
    }

    @Bean
    @Primary
    public DataSource routingDataSource(@Qualifier("shard0") DataSource shard0,
                                        @Qualifier("shard1") DataSource shard1) {
        // 두 물리 샤드 각각에 orders 테이블을 만들어 둔다.
        // (라우팅 DS는 시작 시점에 어느 샤드를 쓸지 모르므로 스키마는 직접 양쪽 모두에 적용)
        initSchema(shard0);
        initSchema(shard1);

        ShardingRoutingDataSource routing = new ShardingRoutingDataSource();

        Map<Object, Object> targets = new HashMap<>();
        targets.put(0, shard0); // 샤드 키 0 → 물리 DB shard0
        targets.put(1, shard1); // 샤드 키 1 → 물리 DB shard1

        routing.setTargetDataSources(targets);
        routing.setDefaultTargetDataSource(shard0); // 컨텍스트가 비었을 때의 기본값
        return routing;
    }

    private DataSource createH2DataSource(String name) {
        HikariDataSource ds = new HikariDataSource();
        ds.setDriverClassName("org.h2.Driver");
        // DB_CLOSE_DELAY=-1 : 앱이 떠 있는 동안 인메모리 DB가 사라지지 않게 유지
        ds.setJdbcUrl("jdbc:h2:mem:" + name + ";DB_CLOSE_DELAY=-1");
        ds.setUsername("sa");
        ds.setPassword("");
        ds.setPoolName(name);
        return ds;
    }

    private void initSchema(DataSource ds) {
        ResourceDatabasePopulator populator =
                new ResourceDatabasePopulator(new ClassPathResource("schema.sql"));
        populator.execute(ds);
    }
}
