package com.educationplatform.repository;

import com.educationplatform.entity.User;

import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByLogin(String login);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") Long id);

    @Modifying
    @Query(value = """
            INSERT INTO users (login, full_name, password_hash, role)
            VALUES (:login, :fullName, :passwordHash, :role)
            ON CONFLICT ON CONSTRAINT uq_users_login DO NOTHING
            """, nativeQuery = true)
    int insertIfLoginAvailable(@Param("login") String login, @Param("fullName") String fullName,
                               @Param("passwordHash") String passwordHash,
                               @Param("role") String role);
}
