package com.example.webApplication.Service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.webApplication.Repository.OtpRepo;
import com.example.webApplication.Repository.RefreshTokenRepo;

@ExtendWith(MockitoExtension.class)
class CleanupJobServiceTest {

    @Mock
    private OtpRepo otpRepo;

    @Mock
    private RefreshTokenRepo refreshTokenRepo;

    @Test
    void purgeExpiredTokensDeletesExpiredOtpsAndRefreshTokensNearNow() {
        when(otpRepo.deleteByExpiresAtBefore(any(Instant.class))).thenReturn(2);
        when(refreshTokenRepo.deleteByExpiresAtBefore(any(Instant.class))).thenReturn(3);

        Instant before = Instant.now();
        CleanupJobService service = new CleanupJobService(otpRepo, refreshTokenRepo);
        service.purgeExpiredTokens();
        Instant after = Instant.now();

        ArgumentCaptor<Instant> otpCutoff = ArgumentCaptor.forClass(Instant.class);
        ArgumentCaptor<Instant> tokenCutoff = ArgumentCaptor.forClass(Instant.class);
        verify(otpRepo).deleteByExpiresAtBefore(otpCutoff.capture());
        verify(refreshTokenRepo).deleteByExpiresAtBefore(tokenCutoff.capture());

        Instant captured = otpCutoff.getValue();
        assertFalse(captured.isBefore(before), "Cutoff should not be before test start");
        assertFalse(captured.isAfter(after), "Cutoff should not be after test end");
        assertEquals(captured, tokenCutoff.getValue(), "Both deletes should use the same cutoff instant");
    }
}
