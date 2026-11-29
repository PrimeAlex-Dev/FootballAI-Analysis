package com.alexstudio.ai.user.service;

import java.util.Locale;
import com.alexstudio.ai.common.exception.BusinessException;
import com.alexstudio.ai.user.dto.UserDtos;
import com.alexstudio.ai.user.entity.UserAccount;
import com.alexstudio.ai.user.entity.UserRole;
import com.alexstudio.ai.user.entity.UserStatus;
import com.alexstudio.ai.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final EntityManager entityManager;
    private final RegistrationRateLimitService registrationLimits;

    public UserService(UserRepository users, PasswordEncoder passwords, EntityManager entityManager,
            RegistrationRateLimitService registrationLimits) {
        this.users = users;
        this.passwords = passwords;
        this.entityManager = entityManager;
        this.registrationLimits = registrationLimits;
    }

    public static String username(String value) {
        String normalized = value == null ? "" : value.trim();
        if (normalized.length() < 3 || normalized.length() > 100) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Username must contain 3 to 100 characters");
        }
        return normalized;
    }

    private String encodePassword(String value) {
        if (value == null || value.length() < 6 || value.length() > 12
                || !value.codePoints().anyMatch(Character::isLetter)
                || !value.codePoints().anyMatch(Character::isDigit)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST,
                    "Password must contain 6 to 12 characters, including a letter and a digit");
        }
        return passwords.encode(value);
    }

    @Transactional
    public UserDtos.UserResponse register(UserDtos.Registration request, String ipKey) {
        registrationLimits.claimSuccess(ipKey);
        return create(request.username(), request.password(), UserRole.CUSTOMER);
    }

    @Transactional
    public UserDtos.UserResponse create(String name, String password, UserRole role) {
        String normalized = username(name);
        if (users.existsByUsernameIgnoreCase(normalized)) {
            throw duplicate();
        }
        try {
            return UserDtos.UserResponse
                    .from(users.saveAndFlush(new UserAccount(normalized, encodePassword(password), role)));
        } catch (DataIntegrityViolationException exception) {
            throw duplicate();
        }
    }

    @Transactional(readOnly = true)
    public UserAccount authenticate(String name, String password) {
        UserAccount user = users.findByUsernameIgnoreCase(name == null ? "" : name.trim()).orElse(null);
        if (user == null || !passwords.matches(password, user.getPasswordHash())) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }
        if (user.getStatus() == UserStatus.BLOCKED) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Account is blocked");
        }
        return user;
    }

    @Transactional(readOnly = true)
    public UserDtos.UserResponse get(Long id) {
        return UserDtos.UserResponse.from(find(id));
    }

    @Transactional(readOnly = true)
    public Page<UserDtos.UserResponse> list(String search, UserRole role, UserStatus status, int page, int size) {
        Specification<UserAccount> filter = (root, query, builder) -> builder.conjunction();
        if (search != null && !search.isBlank()) {
            String value = search.trim().toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_",
                    "\\_");
            filter = filter.and((root, query, builder) -> builder.like(builder.lower(root.get("username")),
                    "%" + value + "%", '\\'));
        }
        if (role != null) {
            filter = filter.and((root, query, builder) -> builder.equal(root.get("role"), role));
        }
        if (status != null) {
            filter = filter.and((root, query, builder) -> builder.equal(root.get("status"), status));
        }
        return users.findAll(filter, PageRequest.of(page, size, Sort.by("id").descending()))
                .map(UserDtos.UserResponse::from);
    }

    @Transactional
    public UserDtos.UserResponse update(Long id, UserDtos.UpdateUser request, Long actorId) {
        lockAdminChanges();
        UserAccount user = locked(id);
        String name = username(request.username());
        if (users.existsByUsernameIgnoreCaseAndIdNot(name, id)) {
            throw duplicate();
        }
        protectLastAdmin(user, request.role(), UserStatus.ACTIVE, actorId);
        user.update(name, request.role());
        try {
            users.flush();
        } catch (DataIntegrityViolationException exception) {
            throw duplicate();
        }
        return UserDtos.UserResponse.from(user);
    }

    @Transactional
    public UserDtos.UserResponse changeStatus(Long id, UserStatus status, Long actorId) {
        lockAdminChanges();
        UserAccount user = locked(id);
        protectLastAdmin(user, user.getRole(), status, actorId);
        user.changeStatus(status);
        return UserDtos.UserResponse.from(user);
    }

    @Transactional
    public void resetPassword(Long id, String password) {
        locked(id).changePassword(encodePassword(password));
    }

    @Transactional
    public void changePassword(Long id, String currentPassword, String newPassword) {
        UserAccount user = locked(id);
        if (!passwords.matches(currentPassword, user.getPasswordHash())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }
        user.changePassword(encodePassword(newPassword));
    }

    @Transactional
    public void logout(Long id) {
        locked(id).revokeTokens();
    }

    @Transactional
    public void delete(Long id, Long actorId) {
        lockAdminChanges();
        UserAccount user = locked(id);
        protectLastAdmin(user, null, UserStatus.BLOCKED, actorId);
        users.delete(user);
    }

    private UserAccount find(Long id) {
        return users.findById(id).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private UserAccount locked(Long id) {
        return users.findLockedById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private void protectLastAdmin(UserAccount user, UserRole nextRole, UserStatus nextStatus, Long actorId) {
        if (user.getRole() == UserRole.ADMIN && user.getStatus() == UserStatus.ACTIVE
                && (nextRole != UserRole.ADMIN || nextStatus != UserStatus.ACTIVE)) {
            if (user.getId().equals(actorId) || users.countByRoleAndStatus(UserRole.ADMIN, UserStatus.ACTIVE) <= 1) {
                throw new BusinessException(HttpStatus.CONFLICT, "Cannot remove an active admin account");
            }
        }
    }

    private BusinessException duplicate() {
        return new BusinessException(HttpStatus.CONFLICT, "Username already exists");
    }

    private void lockAdminChanges() {
        entityManager.createNativeQuery("select pg_advisory_xact_lock(31415926)").getSingleResult();
    }
}
