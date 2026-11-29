package com.alexstudio.ai;

import com.alexstudio.ai.common.exception.BusinessException;
import com.alexstudio.ai.user.entity.UserAccount;
import com.alexstudio.ai.user.entity.UserRole;
import com.alexstudio.ai.user.repository.UserRepository;
import com.alexstudio.ai.user.service.RegistrationRateLimitService;
import com.alexstudio.ai.user.service.UserService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UserPasswordRulesTests {
    @Test
    void acceptsSixToTwelveCharactersWithLetterAndDigitAndKeepsBcrypt() {
        UserRepository users = mock(UserRepository.class);
        when(users.saveAndFlush(any(UserAccount.class))).thenAnswer(invocation -> invocation.getArgument(0));
        UserService service = new UserService(users, new BCryptPasswordEncoder(), mock(EntityManager.class),
                mock(RegistrationRateLimitService.class));
        for (String password : new String[]{"abc123", "ABC123", "abc123!", "Abc123456789"}) {
            service.create("sample", password, UserRole.CUSTOMER);
        }
        org.mockito.ArgumentCaptor<UserAccount> saved = org.mockito.ArgumentCaptor.forClass(UserAccount.class);
        org.mockito.Mockito.verify(users, org.mockito.Mockito.times(4)).saveAndFlush(saved.capture());
        assertThat(saved.getAllValues()).allSatisfy(user -> assertThat(user.getPasswordHash()).startsWith("$2"));
        for (String password : new String[]{"Abc12", "Abc1234567890", "abcdef", "123456", "!!!!!!"}) {
            assertThatThrownBy(() -> service.create("sample", password, UserRole.CUSTOMER))
                    .isInstanceOf(BusinessException.class);
        }
    }
}
