package com.educationplatform.service;


import static com.educationplatform.entity.CourseStatus.PUBLISHED;
import static com.educationplatform.entity.TaskDifficulty.EASY;
import static com.educationplatform.entity.TaskLanguage.SQL;
import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.educationplatform.dto.ContentDtos.AdminCourse;
import com.educationplatform.dto.ContentDtos.CourseRequest;
import com.educationplatform.dto.ContentDtos.LessonRequest;
import com.educationplatform.dto.ContentDtos.TaskRequest;
import com.educationplatform.exception.ApiException;
import com.educationplatform.PostgresTestDatabase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

@EnabledIfSystemProperty(named = "content.postgres.it", matches = "true|local")
@SpringBootTest
@ActiveProfiles("content-it")
class ContentPublicationIT {

    private static final PostgresTestDatabase DATABASE =
            new PostgresTestDatabase("content.postgres.it", "content_publication_it");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        DATABASE.configure(registry);
    }

    @AfterAll
    static void releaseDatabase() {
        DATABASE.close();
    }

    @Autowired private ContentService service;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private TransactionTemplate transaction;

    @Test
    void publicationWaitsForEarlierTaskCreationAndSeesTheCommittedTask() throws Exception {
        long courseId = service.createCourse(new CourseRequest("Курс", "Описание")).id();
        long lessonId = service.createLesson(courseId, new LessonRequest("Урок", 1, "Теория")).id();
        CompletableFuture<Integer> editorPid = new CompletableFuture<>();
        CompletableFuture<Integer> publisherPid = new CompletableFuture<>();
        CountDownLatch release = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<?> edit = executor.submit(() -> holdAfterOperation(editorPid, release,
                    () -> service.createTask(lessonId, new TaskRequest(1, SQL, "Верните число", EASY, "SELECT 1"))));
            try {
                int holder = editorPid.get(10, SECONDS);
                Future<AdminCourse> publication = executor.submit(() -> transaction.execute(status -> {
                    publisherPid.complete(backendPid());
                    return service.publishCourse(courseId);
                }));
                awaitPostgresBlock(holder, publisherPid.get(10, SECONDS), publication);
                release.countDown();
                edit.get(10, SECONDS);
                assertThat(publication.get(10, SECONDS).status()).isEqualTo(PUBLISHED);
                assertThat(service.studentLesson(lessonId).tasks()).hasSize(1);
            } finally {
                release.countDown();
            }
        }
    }

    @Test
    void editWaitingForPublicationCannotChangePublishedContent() throws Exception {
        long courseId = service.createCourse(new CourseRequest("Курс", "Описание")).id();
        long lessonId = addCompleteLesson(courseId);
        CompletableFuture<Integer> publisherPid = new CompletableFuture<>();
        CompletableFuture<Integer> editorPid = new CompletableFuture<>();
        CountDownLatch release = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<?> publication = executor.submit(() -> holdAfterOperation(publisherPid, release,
                    () -> service.publishCourse(courseId)));
            try {
                int holder = publisherPid.get(10, SECONDS);
                Future<?> edit = executor.submit(() -> transaction.execute(status -> {
                    editorPid.complete(backendPid());
                    return service.updateLesson(lessonId, new LessonRequest("Новое название", 1, "Новая теория"));
                }));
                awaitPostgresBlock(holder, editorPid.get(10, SECONDS), edit);
                release.countDown();
                publication.get(10, SECONDS);
                assertThatThrownBy(() -> edit.get(10, SECONDS)).isInstanceOf(ExecutionException.class)
                        .hasCauseInstanceOf(ApiException.class)
                        .cause().isInstanceOfSatisfying(ApiException.class,
                                failure -> assertThat(failure.error().code()).isEqualTo("COURSE_PUBLISHED"));
                assertThat(service.studentLesson(lessonId).title()).isEqualTo("Урок");
            } finally {
                release.countDown();
            }
        }
    }

    private void holdAfterOperation(CompletableFuture<Integer> holderPid, CountDownLatch release, Runnable operation) {
        try {
            transaction.executeWithoutResult(status -> {
                int pid = backendPid();
                operation.run();
                holderPid.complete(pid);
                await(release);
            });
        } catch (RuntimeException | Error failure) {
            holderPid.completeExceptionally(failure);
            throw failure;
        }
    }

    private int backendPid() {
        return jdbc.queryForObject("SELECT pg_backend_pid()", Integer.class);
    }

    private void awaitPostgresBlock(int holder, int waiter, Future<?> operation)
            throws InterruptedException, ExecutionException {
        assertThat(waiter).isNotEqualTo(holder);
        long deadline = System.nanoTime() + SECONDS.toNanos(5);
        do {
            // The observing connection is separate from the two application transactions.
            if (Boolean.TRUE.equals(jdbc.queryForObject("SELECT ? = ANY(pg_blocking_pids(?))",
                    Boolean.class, holder, waiter))) {
                return;
            }
            if (operation.isDone()) {
                operation.get();
                throw new AssertionError("The operation completed before PostgreSQL reported a lock wait");
            }
            MILLISECONDS.sleep(25);
        } while (System.nanoTime() < deadline);
        throw new AssertionError("PostgreSQL did not report backend " + holder + " blocking backend " + waiter);
    }

    private long addCompleteLesson(long courseId) {
        long lessonId = service.createLesson(courseId, new LessonRequest("Урок", 1, "Теория")).id();
        service.createTask(lessonId, new TaskRequest(1, SQL, "Верните число", EASY, "SELECT 1"));
        return lessonId;
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(30, SECONDS)) {
                throw new AssertionError("Timed out waiting for the concurrent transaction");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Interrupted while waiting for the concurrent transaction", exception);
        }
    }
}
