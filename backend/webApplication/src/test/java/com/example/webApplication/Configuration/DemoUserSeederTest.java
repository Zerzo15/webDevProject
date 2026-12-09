package com.example.webApplication.Configuration;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.example.webApplication.Entity.User;
import com.example.webApplication.Repository.UserRepo;

@ExtendWith(MockitoExtension.class)
class DemoUserSeederTest {

    @Mock
    private UserRepo userRepo;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Test
    void runThrowsWhenSeedPasswordIsUnset() {
        DemoUserSeeder seeder = new DemoUserSeeder(userRepo, passwordEncoder);
        ReflectionTestUtils.setField(seeder, "demoPassword", "");

        assertThrows(IllegalStateException.class, () -> seeder.run(new DefaultApplicationArguments()));
        verify(userRepo, never()).save(any());
    }

    @Test
    void runSkipsSoftDeletedOrExistingAccountsAndSeedsMissingOnes() {
        DemoUserSeeder seeder = new DemoUserSeeder(userRepo, passwordEncoder);
        ReflectionTestUtils.setField(seeder, "demoPassword", "TestDemoPass@123");

        when(userRepo.countAnyByEmailOrPhone("admin@welo.vn", "0900000001")).thenReturn(1L);
        when(userRepo.countAnyByEmailOrPhone("staff@welo.vn", "0900000002")).thenReturn(0L);
        when(userRepo.countAnyByEmailOrPhone("customer@welo.vn", "0900000003")).thenReturn(0L);
        when(passwordEncoder.encode("TestDemoPass@123")).thenReturn("hashed");

        seeder.run(new DefaultApplicationArguments());

        verify(userRepo, times(2)).save(any(User.class));
    }
}
