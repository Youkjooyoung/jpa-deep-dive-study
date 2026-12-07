## 변경

- `Todo`에 `changeTitle` 메서드를 추가했다. 기존 `Todo`에는 제목을 바꾸는 메서드가 없어서 변경 감지 실험을 할 수 없었다.
- `PersistenceContextTest`를 추가하고 1차 캐시 실험(`findTwiceWithSameIdExecutesSelectOnce`)을 작성했다.

## 검증

### 실험 1. 1차 캐시

- 테스트: `PersistenceContextTest.findTwiceWithSameIdExecutesSelectOnce`
- 실행: IDE 테스트 러너로 실행. 제출 전 `mvn clean test`로 전체 확인.
- 순서: `persist` -> `flush`-> `clear` -> `observation.reset()` -> 같은 id로 `find` 2회
- 예상 SQL: 첫 번째 `find`에서 SELECT 1번, 두 번째 `find`에서는 SQL 없음
- 실제 SQL: 예상과 같음. 첫 번째 `find`에서만 발생했고 `preparedStatementCount()`는 1.

```sql
select t1_0.id, t1_0.title from todo t1_0 where t1_0.id=?
```

- 비교 실험: fixture의 `clear()`를 주석 처리하고 다시 실행했다.

| `clear()` | `from todo` SELECT | 테스트 결과 |
|---|---|---|
| 있음 | 1번 | 통과 |
| 없음 | 0번 | 실패 (1을 기대했으나 0) |

`clear()`가 없으면 `persist`로 등록된 엔티티가 1차 캐시에 남아 있어서 첫 번째 `find`도 DB에 가지 않았다.

## 선택 근거

- fixture에서 `flush` 뒤에 `clear`를 호출했다. 비우지 않으면 첫 조회가 캐시에서 나와 "DB에서 한 번 읽는다"를 관측할 수 없기 때문이다.
- 아직 확인하지 못한 것: 서로 다른 트랜잭션(다른 영속성 컨텍스트) 사이에서 캐시가 공유되지 않는지는 직접 실험하지 않았다.

## 근거형 질문

### 1. 1차 캐시가 애플리케이션 전역 캐시가 아닌 이유는 무엇인가요?

- 최초 판단: 1차 캐시라는 말을 이해하지 못했다. 캐시라는 이름 때문에 프로그램 전체에 공유되는 저장소라고 생각했다.
- 연결한 코드·테스트·로그: `PersistenceContextTest.findTwiceWithSameIdExecutesSelectOnce`. `clear()` 유무에 따라 SELECT가 1번과 0번으로 달라진 로그.
- 검증 후 답변: 1차 캐시는 영속성 컨텍스트 안에 있고, 영속성 컨텍스트는 트랜잭션 단위로 생겼다가 사라진다. `clear()`로 영속성 컨텍스트를 비우자 같은 id 조회에 SELECT가 다시 나갔다. 다만 다른 트랜잭션과 공유되지 않는다는 것은 이번 실험으로 직접 확인하지 못했다.

### 2. 같은 식별자의 엔티티 동일성은 어떤 범위에서 보장되며 어떻게 확인했나요?

- 최초 판단:객체의 메모리 주소가 같은것이라고 생각함. ==> `==` , 같은 id로 조회하면 같은 결과가 나올것이라고 판단함.
- 연결한 코드·테스트·로그:`PersistenceContextTest.java`
                        메서드 : `findTwiceWithSameIdReturnsSameInstance` ==> 동일성 실험
                        메서드 : `findAfterClearReturnsDifferentInstance` ==> Clear 전후 비교
                        로그 :  (동일성)
                                select t1_0.id,t1_0.title from todo t1_0 where t1_0.id=?

                                (clear 전후)
                                select t1_0.id,t1_0.title from todo t1_0 where t1_0.id=?
- 검증 후 답변: `findTwiceWithSameIdReturnsSameInstance`의 메서드의 동일성 실험에서는 같은객체였음. SQL은 1번 , 두번째 조회는 DB에 가지 않고 캐시의 객체를 그대로 돌려줌
                `findAfterClearReturnsDifferentInstance`의 메서드의 동일성 실험 clear 전후 비교에서는 다른객체였음. SQL은 2번, clear()이후 DB에서 다시 읽어와 새 객체를 생성
                ==> 동일성 판별 : isSameAs(), isNotSameAs()
                SELECT 횟수 : preparestatementCount() 의 isEqualTo(1) / isEqualTo(2)

                ** 최초의 판단과 다르게 같은 id라고 해서 항상 같은 객체가 나오지않았다. 
                동일성은 같은 "영속성 컨텍스트" 안에서 보장된다.
                다만 다른 트랜잭션과 공유되지 않는다는 것은 이번 실험으로 직접 확인하지 못했다

### 3. 변경 감지는 어떤 시점에 어떤 정보를 비교해 UPDATE를 만들나요?

- 최초 판단:
- 연결한 코드·테스트·로그:
- 검증 후 답변:

### 4. 쓰기 지연이 실제 SQL 실행 순서를 바꾸는 지점을 로그로 어떻게 증명했나요?

- 최초 판단:
- 연결한 코드·테스트·로그:
- 검증 후 답변:

## 리뷰 반영

자동 리뷰 수신 전