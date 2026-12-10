package dev.dosya.sdk.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CreateShareLinkParamsTest {

    @Test
    @SuppressWarnings("deprecation")
    void anUnknownLockModeStringThrowsInsteadOfDroppingTheProtection() {
        assertThatThrownBy(() -> new CreateShareLinkParams().lockMode("passwrod"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("passwrod");
        assertThatThrownBy(() -> new CreateShareLinkParams().lockMode((String) null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @SuppressWarnings("deprecation")
    void knownLockModeStringsStillWork() {
        assertThat(new CreateShareLinkParams().lockMode("full_lock").password("secret-123").toBody())
                .containsEntry("lock_mode", "full_lock")
                .containsEntry("password", "secret-123");
        assertThat(new CreateShareLinkParams().lockMode("view_only").toBody()).containsEntry("lock_mode", "view_only");
    }

    @Test
    void aNullOrEmptyPasswordThrows() {
        assertThatThrownBy(() -> new CreateShareLinkParams().password(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CreateShareLinkParams().password("")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aNullTypedLockModeThrows() {
        assertThatThrownBy(() -> new CreateShareLinkParams().lockMode((LockMode) null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void unsetFieldsStayOutOfTheBody() {
        assertThat(new CreateShareLinkParams().expiresInDays(7).toBody()).containsOnlyKeys("expires_in_days");
    }
}
