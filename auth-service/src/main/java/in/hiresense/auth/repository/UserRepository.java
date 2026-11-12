package in.hiresense.auth.repository;

import in.hiresense.auth.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for User entity.
 * Replaces the legacy UserDAO with its raw JDBC queries.
 */
@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    /**
     * Filtered user search for the admin panel.
     * Mirrors the legacy UserDAO.getFilteredUsers() method:
     * - Excludes admin users
     * - Filters by name/email search, role, and status
     */
    @Query("SELECT u FROM User u WHERE u.role <> 'admin' " +
           "AND (:search IS NULL OR u.name LIKE %:search% OR u.email LIKE %:search%) " +
           "AND (:role IS NULL OR u.role = :role) " +
           "AND (:status IS NULL OR u.status = :status) " +
           "ORDER BY u.createdAt DESC")
    List<User> findFilteredUsers(
            @Param("search") String search,
            @Param("role") String role,
            @Param("status") String status
    );
}
