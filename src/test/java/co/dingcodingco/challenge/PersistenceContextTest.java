package co.dingcodingco.challenge;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

@DataJpaTest
class PersistenceContextTest {
    @Autowired
    private EntityManager entityManager;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Test
    void findTwiceWithSameIdExecutesSelectOnce() { // void 같은_id로_두번_조회하면_SELECT는_한번만_나간다()
        // (준비) 관측 도구
        JpaObservation observation = new JpaObservation(entityManagerFactory);

        // (fixture) Todo 하나를 DB에 넣고 영속성 컨텍스트를 비운다
        Todo todo = new Todo("1차 캐시 실험");
        entityManager.persist(todo);
        entityManager.flush();
        entityManager.clear();
        Long id = todo.getId();

        // (reset) fixture에서 나간 SQL 기록을 지운다
        observation.reset();

        // (동작) 같은 id로 두 번 조회한다
        Todo first = entityManager.find(Todo.class, id);
        Todo second = entityManager.find(Todo.class, id);

        // (검증) SELECT가 한 번만 나갔는지 확인한다
        assertThat(first).isNotNull();
        assertThat(second).isNotNull();
        assertThat(observation.preparedStatementCount()).isEqualTo(1);
        assertThat(observation.statements())
                .hasSize(1)
                .allMatch(sql -> sql.toLowerCase().startsWith("select"));
    }

    @Test
    void findTwiceWithSameIdReturnsSameInstance() { // void 같은_id로_두번_조회하면_같은_인스턴스다()
        // (준비) 관측 도구
        JpaObservation observation = new JpaObservation(entityManagerFactory);

        // (fixture) Todo 하나를 DB에 넣고 영속성 컨텍스트를 비운다
        Todo todo = new Todo("1.동일성 실험");
        entityManager.persist(todo);
        entityManager.flush();
        entityManager.clear();
        Long id = todo.getId();

        // (reset) fixture에서 나간 SQL 기록을 지운다
        observation.reset();

        // (동작) 같은 id로 두 번 조회한다
        Todo first = entityManager.find(Todo.class, id);
        Todo second = entityManager.find(Todo.class, id);

        // (검증) 두 조회 결과가 같은 인스턴스이고 SELECT는 한번만 나갔는지 확인
        assertThat(second).isSameAs(first);
        assertThat(observation.preparedStatementCount()).isEqualTo(1);
    }

    @Test
    void findAfterClearReturnsDifferentInstance() { // void clear_후_다시_조회하면_다른_인스턴스다()
        // (준비) 관측 도구
        JpaObservation observation = new JpaObservation(entityManagerFactory);

        // (fixture) Todo 하나를 DB에 넣고 영속성 컨텍스트를 비운다
        Todo todo = new Todo("2.동일성 실험 -clear 이후");
        entityManager.persist(todo);
        entityManager.flush();
        entityManager.clear();
        Long id = todo.getId();

        // (reset) fixture에서 나간 SQL 기록을 지운다
        observation.reset();

        // (동작) 조회 하고 영속성 컨텍스트를 지우고 다시 조회함
        Todo first = entityManager.find(Todo.class, id);
        entityManager.clear();
        Todo second = entityManager.find(Todo.class, id);

        // (검증) 두 조회 결과가 다른 인스턴스이고 SELECT는 두 번 나갔는지 확인
        assertThat(second).isNotSameAs(first);
        assertThat(observation.preparedStatementCount()).isEqualTo(2);
    }

    @Test
    void changeTitleExecutesUpdateOnFlush() {
        // (준비) 관측 도구
        JpaObservation observation = new JpaObservation(entityManagerFactory);

        // (fixture) Todo 하나를 DB에 넣고 영속성 컨텍스트를 비운다
        Todo todo = new Todo("3.변경 감지 실험");
        entityManager.persist(todo);
        entityManager.flush();
        entityManager.clear();
        Long id = todo.getId();

        Todo found = entityManager.find(Todo.class, id); // find로 했다가 메서드와 변수랑 헷갈려서
                                                         // found로 변경함

        // (reset) fixture에서 나간 SQL 기록을 지운다
        observation.reset();

        // 제목만 변경
        found.changeTitle("3.변경 감지 실험 - UPDATE");

        // 값을 바꾼 직후 SQL 나가지않음
        assertThat(observation.preparedStatementCount()).isEqualTo(0);
        entityManager.flush();

        // flush 후 UPDATE 나갔는지 확인
        assertThat(observation.statements()).anyMatch(sql -> sql.toLowerCase().startsWith("update todo"));
    }

    @Test
    void persistDelaysInsertUntilFlush() {

        // 관측도구준비
        JpaObservation observation = new JpaObservation(entityManagerFactory);

        // 시작전에 기록 비우기
        observation.reset();

        // Todo 2개 persist
        entityManager.persist(new Todo("4. 쓰기 지연_1"));
        entityManager.persist(new Todo("4. 쓰기 지연_2"));

        // persist 직후 INSERT X
        assertThat(observation.statements()).noneMatch(sql -> sql.toLowerCase().startsWith("insert into todo"));

        // flush
        entityManager.flush();

        // flush 후 INSERT 2개
        assertThat(observation.statements()).filteredOn(sql -> sql.toLowerCase().startsWith("insert into todo"))
                .hasSize(2);
    }
}

// @BeforeEach --> 코드양을 줄일 수 있음.
// void setUp() {
// observation = new JpaObservation(entityManagerFactory);

// Todo todo = new Todo("영속성 컨텍스트 실험");
// entityManager.persist(todo);
// entityManager.flush();
// entityManager.clear();

// savedId = todo.getId();
// }