package in.hiresense.auth.service;

import in.hiresense.auth.dto.UserDTO;
import in.hiresense.auth.entity.User;
import in.hiresense.auth.exception.UserNotFoundException;
import in.hiresense.auth.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * User management service for admin operations.
 *
 * Replaces legacy AdminPanelServlet (user portion), BlockUserServlet, UnblockUserServlet.
 */
@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;
    private final EmailService emailService;

    public UserService(UserRepository userRepository, EmailService emailService) {
        this.userRepository = userRepository;
        this.emailService = emailService;
    }

    /**
     * Get user by ID.
     * Mirrors legacy UserDAO.getUserById().
     */
    public UserDTO getUserById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException(id));
        return toDTO(user);
    }

    /**
     * Get current user profile by ID (from gateway header).
     */
    public UserDTO getCurrentUser(Long userId) {
        return getUserById(userId);
    }

    /**
     * Get filtered users for admin panel.
     * Mirrors legacy UserDAO.getFilteredUsers().
     * Excludes admin users, supports search by name/email, filter by role and status.
     */
    public List<UserDTO> getFilteredUsers(String search, String role, String status) {
        // Normalize empty strings to null for the query
        String normalizedSearch = (search != null && !search.trim().isEmpty()) ? search.trim() : null;
        String normalizedRole = (role != null && !role.trim().isEmpty() && !"all".equalsIgnoreCase(role)) ? role.trim() : null;
        String normalizedStatus = (status != null && !status.trim().isEmpty() && !"all".equalsIgnoreCase(status)) ? status.trim() : null;

        return userRepository.findFilteredUsers(normalizedSearch, normalizedRole, normalizedStatus)
                .stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    /**
     * Block a user account.
     * Mirrors legacy BlockUserServlet + activates sendAccountActionNotice().
     */
    @Transactional
    public void blockUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));

        user.setStatus("blocked");
        userRepository.save(user);

        // Send block notification email (legacy code had this defined but never called)
        emailService.sendAccountActionNotice(user.getEmail(), user.getName(), "blocked");

        log.info("User blocked: id={}, email={}", userId, user.getEmail());
    }

    /**
     * Unblock a user account.
     * Mirrors legacy UnblockUserServlet + activates sendAccountActionNotice().
     */
    @Transactional
    public void unblockUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));

        user.setStatus("active");
        userRepository.save(user);

        // Send unblock notification email
        emailService.sendAccountActionNotice(user.getEmail(), user.getName(), "unblocked");

        log.info("User unblocked: id={}, email={}", userId, user.getEmail());
    }

    /**
     * Convert entity to DTO (never expose password).
     */
    private UserDTO toDTO(User user) {
        return UserDTO.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .role(user.getRole())
                .status(user.getStatus())
                .createdAt(user.getCreatedAt())
                .build();
    }
}
