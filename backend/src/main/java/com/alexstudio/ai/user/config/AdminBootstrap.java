package com.alexstudio.ai.user.config;

import com.alexstudio.ai.user.entity.UserRole;
import com.alexstudio.ai.user.repository.UserRepository;
import com.alexstudio.ai.user.service.UserService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrap implements ApplicationRunner {
    private final UserRepository users;
    private final UserService service;
    private final String username;
    private final String password;

    public AdminBootstrap(UserRepository users, UserService service,
            @Value("${app.auth.bootstrap-username}") String username,
            @Value("${app.auth.bootstrap-password}") String password) {
        this.users = users;
        this.service = service;
        this.username = username;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        if (users.count() == 0 && !username.isBlank() && !password.isBlank()) {
            service.create(username, password, UserRole.ADMIN);
        }
    }
}
