## 변경

- `Todo`에 `changeTitle()` 추가. 제목 바꿀 메서드가 없어서 변경 감지 실험을 못 했음.
- `PersistenceContextTest` 추가. 4대 기능 테스트 5개.
  - 1차 캐시: `findTwiceWithSameIdExecutesSelectOnce`
  - 동일성: `findTwiceWithSameIdReturnsSameInstance`, `findAfterClearReturnsDifferentInstance`
  - 변경 감지: `changeTitleExecutesUpdateOnFlush`
  - 쓰기 지연: `persistDelaysInsertUntilFlush`

## 검증

- 실행: `mvn clean test`
- 측정 직전 `reset()`, 이후 `preparedStatementCount()`와 `statements()`로 검증
- fixture: persist → flush → clear (실험 4 제외)

### 실험 1. 1차 캐시

- find 2번 → SELECT 1번
- `clear()` 빼면 SELECT 0번 (persist한 엔티티가 캐시에 남음)

```sql
select t1_0.id, t1_0.title from todo t1_0 where t1_0.id=?
```

### 실험 2. 동일성

- find 2번 → SELECT 1번, 같은 객체 (`isSameAs`)
- find → clear → find → SELECT 2번, 다른 객체 (`isNotSameAs`)

### 실험 3. 변경 감지

- changeTitle 직후 SQL 0개, flush 때 UPDATE 1번. 앞에 SELECT 없음.

```sql
update todo set title=? where id=?
```

### 실험 4. 쓰기 지연

- persist 2번 직후 INSERT 0개, flush 때 INSERT 2개

```sql
insert into todo (title, id) values (?, ?)
insert into todo (title, id) values (?, ?)
```

## 선택 근거

- fixture에서 clear 호출: 안 비우면 첫 조회도 캐시에서 나옴.
- 변경 감지는 find 뒤에 reset: 조회 SELECT가 검증에 안 섞이게.
- 쓰기 지연은 SQL 개수 대신 INSERT 유무로 검증: 시퀀스가 50개씩 미리 받아 둬서 조회 횟수가 일정하지 않음.
- `setTitle` 대신 `changeTitle`: 제목 수정이라는 동작이 드러나게.
- 확인 못 한 것: 다른 트랜잭션끼리 캐시·동일성 공유 여부.

### JDBC 대비

JDBC로 하면 아래를 전부 직접 관리해야 함.

- 1차 캐시: 조회마다 SELECT 실행. 줄이려면 캐시를 직접 만들어야 함.
- 동일성: 매번 `new Todo(...)`라 같은 행도 다른 객체.
- 변경 감지: UPDATE를 직접 써야 하고, 뭐가 바뀌었는지도 직접 비교해야 함.
- 쓰기 지연: `executeUpdate()` 즉시 전송. 모으려면 `addBatch()`로 직접 묶어야 함.
- JDBC 코드로 직접 비교하진 않음.

## 근거형 질문

### 1. 1차 캐시가 애플리케이션 전역 캐시가 아닌 이유는 무엇인가요?

- 최초 판단: 이름 때문에 프로그램 전체가 같이 쓰는 저장소라고 생각함.
- 연결한 코드·테스트·로그: `findTwiceWithSameIdExecutesSelectOnce`, clear 유무에 따라 SELECT 1번 / 0번.
- 검증 후 답변: 1차 캐시는 영속성 컨텍스트 안에 있고, clear로 비우면 다시 SELECT가 나감. 영속성 컨텍스트는 트랜잭션 단위라 전역이 아님.

### 2. 같은 식별자의 엔티티 동일성은 어떤 범위에서 보장되며 어떻게 확인했나요?

- 최초 판단: 같은 id면 항상 같은 객체(`==`)일 줄 알았음.
- 연결한 코드·테스트·로그: `findTwiceWithSameIdReturnsSameInstance`, `findAfterClearReturnsDifferentInstance`.
- 검증 후 답변: clear 전엔 같은 객체, clear 후엔 다른 객체. 같은 영속성 컨텍스트 안에서만 보장됨.

### 3. 변경 감지는 어떤 시점에 어떤 정보를 비교해 UPDATE를 만들나요?

- 최초 판단: changeTitle() 호출 순간 UPDATE가 나갈 줄 알았음. 뭘 비교하는지는 몰랐음.
- 연결한 코드·테스트·로그: `changeTitleExecutesUpdateOnFlush`, 실험 3 로그.
- 검증 후 답변: flush 때 나감. UPDATE 앞에 SELECT가 없었으니 DB가 아니라 스냅샷과 지금 값을 비교한 것.

### 4. 쓰기 지연이 실제 SQL 실행 순서를 바꾸는 지점을 로그로 어떻게 증명했나요?

- 최초 판단: INSERT가 flush 때 한꺼번에 나갈 것 같음 (12/03 flush 주석 실험 보고).
- 연결한 코드·테스트·로그: `persistDelaysInsertUntilFlush`, 실험 4 로그.
- 검증 후 답변: 맞았음. 코드에선 persist가 먼저지만 INSERT는 쓰기 지연 SQL 저장소에 모였다가 flush 때 나감. 이게 순서를 바꾸는 지점.

## 리뷰 반영
CodeRabbit --> 지적없음
자동 리뷰 수신 전