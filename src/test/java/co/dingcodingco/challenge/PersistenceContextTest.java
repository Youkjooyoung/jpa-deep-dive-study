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
    void findTwiceWithSameIdExecutesSelectOnce() {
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
    void findTwiceWithSameIdReturnsSameInstance() {
        // (준비) 관측 도구
        JpaObservation observation = new JpaObservation(entityManagerFactory);

        // (fixture) Todo 하나를 DB에 넣고 영속성 컨텍스트를 비운다
        Todo todo = new Todo("동일성 실험");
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
    void findAfterClearReturnsDifferentInstance() {
        // (준비) 관측 도구
        JpaObservation observation = new JpaObservation(entityManagerFactory);

        // (fixture) Todo 하나를 DB에 넣고 영속성 컨텍스트를 비운다
        Todo todo = new Todo("동일성 실험 -clear 이후");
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
}