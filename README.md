# Spring Boot 샤딩 데모 — 두 방식 한 프로젝트

DB 샤딩(sharding)을 **실제로 돌아가는 코드**로 보여주는 학습용 프로젝트입니다.
실무에서 가장 많이 쓰는 두 방식을 한 프로젝트에 담아 비교합니다.

| | 방식 1 | 방식 2 |
|---|---|---|
| 이름 | `AbstractRoutingDataSource` | Apache **ShardingSphere-JDBC** |
| 성격 | 순수 Spring, 직접 라우팅 | 전용 미들웨어(라이브러리) |
| 프로파일 | `routing` (기본) | `shardingsphere` |
| 한 줄 요약 | "쿼리 나가기 직전에 내가 직접 DB를 고른다" | "SQL을 가로채 라이브러리가 알아서 고른다" |

> 샤딩의 본질: **샤드 키(shard key)로 '어느 DB에 저장/조회할지'를 계산해 라우팅하는 것.**
> 저장할 때도 조회할 때도 **같은 키로 같은 계산**을 하므로 데이터는 항상 같은 DB를 찾아갑니다.
> 이 데모의 샤드 키는 `userId`, 계산식은 `userId % 2` 입니다.

샤드는 H2 인메모리 DB 2개로 띄우므로 **DB 설치가 필요 없습니다.**

---

## 1. 빠른 실행

```bash
# 방식 1 (기본 프로파일이 routing)
./gradlew bootRun

# 방식 2
SPRING_PROFILES_ACTIVE=shardingsphere ./gradlew bootRun
# (Windows PowerShell)  $env:SPRING_PROFILES_ACTIVE='shardingsphere'; ./gradlew bootRun
```

웹 서버가 없으므로 데모(`CommandLineRunner`)가 끝나면 앱이 스스로 종료됩니다.

## 1-2. 테스트 (UI 없이 검증하는 법)

UI가 없으니 **자동화 테스트로 검증**하는 게 정석입니다. 세 가지 방법이 있습니다.

**① 자동화 테스트 (권장)** — `src/test`에 두 방식의 통합 테스트가 있습니다.

```bash
./gradlew test
```

- `RoutingShardingTest` : 저장/조회가 같은 샤드로 가는지 + 짝/홀 userId가 물리 샤드(shard0/shard1)에 2:3으로 나뉘는지 검증
- `ShardingSphereShardingTest` : 샤딩 코드 없이 자동 라우팅되는지 + `findAll()`이 모든 샤드를 합쳐 5건을 돌려주는지 검증

> 주의: `@SpringBootTest`는 컨텍스트를 띄울 때 데모용 `CommandLineRunner`도 함께 실행하므로,
> 테스트에서는 `demo.runner.enabled=false`로 꺼서 DB 오염을 막습니다(테스트 클래스에 이미 적용됨).

**② 데모 실행** — `./gradlew bootRun`으로 콘솔 출력(저장→조회→분포)을 눈으로 확인.

**③ REST/H2 콘솔** — 직접 찔러보고 싶다면 컨트롤러나 H2 콘솔을 붙일 수 있습니다(기본 미포함).

---

## 2. 프로젝트 구조

```
src/main/java/com/example/sharding/
├── domain/                          # 두 방식이 공유 — 샤딩 코드 없음
│   ├── Order.java                   #   userId가 샤드 키. ID는 앱이 직접 채번
│   └── OrderRepository.java         #   평범한 Spring Data JPA 리포지토리
│
├── routing/                         # ▶ 방식 1: AbstractRoutingDataSource
│   ├── ShardContext.java            #   "지금 스레드는 몇 번 샤드" 를 담는 ThreadLocal
│   ├── ShardingRoutingDataSource.java  # 커넥션 직전에 목적지 DB를 바꿔치기
│   ├── ShardResolver.java           #   userId % 2 → 샤드 번호
│   ├── RoutingDataSourceConfig.java #   샤드 2개 + 라우팅 DS 등록(@Primary)
│   └── RoutingOrderService.java     #   set → 작업 → clear
│
├── shardingsphere/                  # ▶ 방식 2: ShardingSphere-JDBC
│   └── ShardingSphereOrderService.java  # 샤딩 코드가 한 줄도 없다
│
└── demo/
    ├── RoutingDemoRunner.java        # routing 프로파일에서 실행
    └── ShardingSphereDemoRunner.java # shardingsphere 프로파일에서 실행

src/main/resources/
├── schema.sql                       # orders 테이블 DDL (두 방식 공유)
├── application.yml                  # 공통 + 기본 프로파일(routing)
├── application-routing.yml          # 방식 1 전용
├── application-shardingsphere.yml   # 방식 2 전용
└── sharding.yaml                    # ★ ShardingSphere 샤딩 규칙 선언
```

핵심 설계 포인트: **`Order`/`OrderRepository`는 두 방식이 그대로 공유합니다.**
샤딩 방식을 바꿔도 도메인/리포지토리 코드는 손대지 않는다는 걸 보여주기 위함입니다.

---

## 3. 방식 1 — AbstractRoutingDataSource

### 동작 원리

Spring이 기본 제공하는 `AbstractRoutingDataSource`는 "커넥션을 내주기 직전에
**어떤 DataSource를 쓸지**" 를 우리에게 묻습니다. 그 질문에 답하는 게
`determineCurrentLookupKey()` 입니다.

```
┌─────────────────────────── 저장: service.save(userId=7) ───────────────────────────┐
│                                                                                     │
│  ① ShardResolver.resolve(7)  =  7 % 2  =  1                                          │
│        └ ShardContext.set(1)        (현재 스레드의 ThreadLocal에 "1" 기록)             │
│                                                                                     │
│  ② orderRepository.save(order)                                                      │
│        └ JPA가 트랜잭션 시작 → 커넥션 요청                                              │
│             └ ShardingRoutingDataSource.determineCurrentLookupKey()                 │
│                   └ ShardContext.get() → 1 반환                                      │
│             └ targets.get(1) = shard1 선택 → shard1 커넥션 획득                        │
│        └ INSERT INTO orders ... → 물리 DB shard1 에 저장 ✅                            │
│                                                                                     │
│  ③ finally { ShardContext.clear() }   (스레드풀 재사용 대비 반드시 정리)                  │
└─────────────────────────────────────────────────────────────────────────────────┘

조회: service.findByUser(7)
  → resolve(7) = 1  (저장 때와 동일 계산)  → ShardContext.set(1)
  → shard1 에서 SELECT → 방금 넣은 데이터 그대로 조회 ✅
```

**중요한 타이밍**: 라우팅 키는 `getConnection()` 시점에 **한 번** 결정됩니다.
하나의 트랜잭션 = 하나의 커넥션 = 하나의 샤드. 그래서 작업 호출 *전에*
`ShardContext.set()`을 해두는 것이 핵심입니다.

### 검증된 실행 결과

```
[저장] 각 주문을 userId로 계산한 샤드에 INSERT
  saved Order{id=1001, userId=1,  ...} → shard 1
  saved Order{id=1002, userId=2,  ...} → shard 0
  saved Order{id=1003, userId=3,  ...} → shard 1
  saved Order{id=1004, userId=4,  ...} → shard 0
  saved Order{id=1005, userId=7,  ...} → shard 1
  saved Order{id=1006, userId=10, ...} → shard 0

[조회] 저장 때와 같은 계산 → 같은 샤드에서 정확히 조회됨
  userId=1 (shard 1) → 1건
  ...

[검증] 물리 샤드별 실제 행 수 (데이터가 분산 저장됐다는 증거)
  shard0 = 3건  (userId 짝수: 2,4,10)
  shard1 = 3건  (userId 홀수: 1,3,7)
```

`shard0`/`shard1`은 서로 다른 물리 H2 DB입니다. 데이터가 실제로 둘로 쪼개져
들어갔음을 `countOnShard()`로 직접 확인합니다.

### 장단점

- 장점: 마법이 없어 **동작이 100% 눈에 보임**. 순수 Spring, 의존성 추가 없음.
  읽기/쓰기 분리, "DB 통째로 몇 개 라우팅" 정도엔 실무에서도 충분.
- 단점: 샤드 키 없는 조회(여러 샤드 동시 조회·정렬·페이징·집계)는 **직접 다 짜야 함.**
  분산 ID, 분산 트랜잭션도 직접. 샤드가 많아지면 급격히 버거워짐.

---

## 4. 방식 2 — Apache ShardingSphere-JDBC

### 동작 원리

ShardingSphere는 **JDBC 드라이버 계층**에 끼어들어 SQL을 가로챕니다.
애플리케이션은 평범한 JDBC/JPA를 쓴다고 믿지만, 실제로는 ShardingSphere가
중간에서 SQL을 파싱·라우팅·재작성하고 결과를 병합합니다.

```
service.save(userId=7)  →  orderRepository.save(...)   (샤딩 코드 0줄)
        │
        ▼  JPA가 만든 논리 SQL:  INSERT INTO orders ... (user_id=7)
┌──────────────────────── ShardingSphere-JDBC ────────────────────────┐
│  1) Parse    : SQL 파싱, 샤딩 컬럼(user_id) 값 7 추출                    │
│  2) Route    : 알고리즘 ds${user_id % 2} = ds${1} = ds1               │
│  3) Rewrite  : 논리테이블 orders → 실제 노드 ds1.orders 로 재작성          │
│  4) Execute  : ds1 에만 실제 INSERT 실행                                │
│  5) Merge    : (조회 시) 여러 샤드 결과를 하나로 합쳐 반환                    │
└──────────────────────────────────────────────────────────────────────┘
        │
        ▼  실제 물리 DB:  ds1.orders 에 INSERT ✅
```

조회는 샤드 키 유무에 따라 갈립니다.

```
findByUser(7)  →  ... WHERE user_id = 7
   → 라우팅으로 ds1 단 하나로만 SQL 전송 (효율적)

findAll()      →  ... (WHERE 없음, 샤드 키 없음)
   → 모든 샤드(ds0, ds1)에 흩뿌리고(scatter) 결과를 합침(gather)
```

### `sharding.yaml` 핵심

```yaml
rules:
  - !SHARDING
    tables:
      orders:
        actualDataNodes: ds${0..1}.orders   # 논리 orders ↔ 물리 ds0.orders / ds1.orders
        databaseStrategy:
          standard:
            shardingColumn: user_id          # 샤드 키
            shardingAlgorithmName: order_db_inline
    shardingAlgorithms:
      order_db_inline:
        type: INLINE                         # Groovy 식
        props:
          algorithm-expression: ds${user_id % 2}   # ← 방식 1과 똑같은 로직
```

### 검증된 실행 결과 (`props.sql-show: true` 라우팅 로그)

```
# 시작 시: CREATE TABLE 이 두 샤드 모두에 broadcast 된다
Actual SQL: ds0 ::: CREATE TABLE IF NOT EXISTS orders ( ... )
Actual SQL: ds1 ::: CREATE TABLE IF NOT EXISTS orders ( ... )

# 저장: user_id % 2 로 ds0/ds1 자동 분기 (서비스 코드엔 샤딩 로직 없음!)
Actual SQL: ds1 ::: insert into orders ... ::: [product-1, 1, 2001]   # 1 → ds1
Actual SQL: ds0 ::: insert into orders ... ::: [product-2, 2, 2002]   # 2 → ds0
Actual SQL: ds1 ::: insert into orders ... ::: [product-3, 3, 2003]   # 3 → ds1
Actual SQL: ds0 ::: insert into orders ... ::: [product-4, 4, 2004]   # 4 → ds0

# 샤드 키 있는 조회: 단일 샤드로만
Actual SQL: ds1 ::: select ... where user_id=? ::: [7]

# 샤드 키 없는 조회(findAll): 모든 샤드에 흩뿌림 → 합침
Actual SQL: ds0 ::: select ... from orders
Actual SQL: ds1 ::: select ... from orders
  total = 6건
```

같은 `orderRepository.save(...)` 호출인데 `user_id`에 따라 `ds0`/`ds1`로
SQL이 갈라져 나가는 걸 로그로 직접 확인할 수 있습니다.

### 장단점

- 장점: 멀티 샤드 조회·정렬·페이징·집계, 분산 ID, 읽기/쓰기 분리 등을
  **설정만으로** 처리. 애플리케이션 코드 거의 무수정. 대규모 실무 사실상 표준.
- 단점: 내부 동작이 가려져 학습 곡선/디버깅 난이도가 있음. 의존성/설정이 무거움.

---

## 5. 두 방식 비교

| 항목 | 방식 1 (RoutingDataSource) | 방식 2 (ShardingSphere) |
|---|---|---|
| 원리 이해 | ⭐ 최고(모두 보임) | 내부가 가려짐 |
| 적용 난이도 | 직접 구현 | 설정(YAML) 선언 |
| 샤드 키 있는 조회 | OK | OK |
| 샤드 키 없는 조회·집계·페이징 | 직접 구현(지옥) | 자동(scatter-gather) |
| 분산 ID / 분산 트랜잭션 | 직접 | 내장 |
| 테이블 단위 샤딩 | 불가(이 구조론) | 가능 |
| 의존성 | 없음(순수 Spring) | 라이브러리 추가 |
| 추천 상황 | 읽기/쓰기 분리, 소수 DB 라우팅, 학습 | 본격 샤딩(수십 샤드, 복잡 쿼리) |

추천 흐름: **원리는 방식 1로 손으로 익히고, 실제 대규모 프로젝트는 방식 2로.**

---

## 6. 만들면서 부딪힌 실전 함정 (그대로 기록)

이 데모를 실제로 돌리며 겪은, 이론서엔 잘 안 나오는 포인트들입니다.

1. **분산 환경의 ID 채번**
   각 샤드가 auto-increment를 쓰면 양쪽이 `1,2,3...`을 발급해 **ID가 충돌**합니다.
   그래서 이 데모는 앱에서 직접 ID를 채번합니다(실무에선 Snowflake 등 분산 ID 생성기).

2. **방식 1의 시작 시점 스키마 생성**
   라우팅 DS는 시작 때 어느 샤드를 쓸지 모릅니다. 그래서 Hibernate DDL을 끄고
   (`ddl-auto: none`) `schema.sql`을 **두 샤드에 각각 직접** 적용했습니다.

3. **방식 2의 `MOD` vs `INLINE`**
   ShardingSphere에서 `MOD`는 *auto-sharding* 알고리즘이라 `actualDataNodes` +
   `standard` 전략과 함께 못 씁니다(`can not use auto sharding algorithm` 에러).
   표준 전략에선 `INLINE`(`ds${user_id % 2}`)을 써야 합니다. — 둘은 결과적으로 같은 계산.

4. **ShardingSphere 5.5.0 배포 버그**
   5.5.0은 의존성 `shardingsphere-test-util`이 Maven Central에 누락돼 빌드가 깨집니다.
   **5.5.2**를 사용했습니다. (artifact 이름도 5.5.x부터 `shardingsphere-jdbc`)

5. **ThreadLocal 정리 필수**
   방식 1에서 `ShardContext.clear()`를 빼먹으면, 스레드풀에서 재사용된 다음 요청이
   엉뚱한 샤드로 갑니다. 반드시 `finally`에서 정리합니다.

6. **샤드 키 = 트랜잭션당 한 번**
   라우팅 키는 커넥션 획득 시점에 한 번 정해집니다. 한 트랜잭션 안에서 여러 샤드를
   넘나들 수 없습니다(그게 필요하면 분산 트랜잭션의 영역).

---

## 7. 더 해볼 거리

- 샤드를 2→3개로 늘려 모듈러 방식의 **재배치(re-sharding)** 문제 체감 → 일관성 해시 학습
- 방식 2에 **읽기/쓰기 분리(`!READWRITE_SPLITTING`)** 규칙 추가
- 방식 2에 `!SHARDING` 의 `keyGenerateStrategy`(Snowflake)로 분산 ID 자동 채번
- 테이블 단위 샤딩(`orders_0`, `orders_1`) + DB 샤딩 조합

---

### 환경
- Java 17, Spring Boot 3.3.5, Spring Data JPA
- Apache ShardingSphere-JDBC 5.5.2
- H2 (인메모리) — 샤드 2개
