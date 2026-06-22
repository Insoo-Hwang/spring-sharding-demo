package com.example.sharding.routing;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * 샤드 키(userId)로 몇 번 샤드인지 계산하는 전략.
 *
 * <p>여기서는 가장 단순한 모듈러(나머지) 방식을 쓴다: {@code userId % 2}.
 * <b>저장할 때도 조회할 때도 정확히 같은 계산</b>을 하기 때문에 데이터는 항상
 * 같은 샤드를 찾아간다. 이게 샤딩의 본질이다.
 *
 * <p>참고: 모듈러 방식은 샤드 개수가 바뀌면(2→3) 대부분의 데이터가 다른 샤드로
 * 재배치돼야 하는 약점이 있다. 실무에서는 이를 줄이려 일관성 해시(consistent hashing)나
 * 레인지/디렉터리 기반 전략을 쓰기도 한다.
 */
@Component
@Profile("routing")
public class ShardResolver {

    public static final int SHARD_COUNT = 2;

    public int resolve(long userId) {
        return (int) (userId % SHARD_COUNT);
    }
}
