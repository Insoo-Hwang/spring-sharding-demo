package com.example.sharding.routing;

/**
 * "지금 이 스레드(=현재 요청)는 몇 번 샤드를 써야 하는가"를 들고 있는 ThreadLocal 보관함.
 *
 * <p>웹 요청 하나는 보통 한 스레드에서 처리되므로, 샤드 번호를 메서드 인자로
 * 일일이 넘기지 않고 스레드에 붙여둔다. {@link ShardingRoutingDataSource}가
 * 커넥션을 얻기 직전에 이 값을 읽어 어느 물리 DB로 갈지 결정한다.
 */
public final class ShardContext {

    private static final ThreadLocal<Integer> CURRENT_SHARD = new ThreadLocal<>();

    private ShardContext() {
    }

    public static void set(int shardId) {
        CURRENT_SHARD.set(shardId);
    }

    public static Integer get() {
        return CURRENT_SHARD.get();
    }

    public static void clear() {
        // ThreadLocal은 스레드풀에서 재사용되므로 반드시 정리해야 한다(메모리 누수/오염 방지).
        CURRENT_SHARD.remove();
    }
}
