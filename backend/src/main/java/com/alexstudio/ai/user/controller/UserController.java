package com.alexstudio.ai.user.controller;

import com.alexstudio.ai.user.dto.UserDtos;
import com.alexstudio.ai.user.entity.UserRole;
import com.alexstudio.ai.user.entity.UserStatus;
import com.alexstudio.ai.user.service.UserService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/users")
public class UserController {
    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    @GetMapping
    public PagedModel<UserDtos.UserResponse> list(@RequestParam(required = false) String search,
            @RequestParam(required = false) UserRole role, @RequestParam(required = false) UserStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return new PagedModel<>(service.list(search, role, status, page, size));
    }

    @GetMapping("/{id}")
    public UserDtos.UserResponse get(@PathVariable @Min(1) Long id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserDtos.UserResponse create(@Valid @RequestBody UserDtos.CreateUser request) {
        return service.create(request.username(), request.password(), request.role());
    }

    @PutMapping("/{id}")
    public UserDtos.UserResponse update(@PathVariable @Min(1) Long id, @Valid @RequestBody UserDtos.UpdateUser request,
            Authentication authentication) {
        return service.update(id, request, Long.valueOf(authentication.getName()));
    }

    @PatchMapping("/{id}/status")
    public UserDtos.UserResponse status(@PathVariable @Min(1) Long id,
            @Valid @RequestBody UserDtos.StatusChange request, Authentication authentication) {
        return service.changeStatus(id, request.status(), Long.valueOf(authentication.getName()));
    }

    @PutMapping("/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@PathVariable @Min(1) Long id, @Valid @RequestBody UserDtos.PasswordReset request) {
        service.resetPassword(id, request.password());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable @Min(1) Long id, Authentication authentication) {
        service.delete(id, Long.valueOf(authentication.getName()));
    }
}
