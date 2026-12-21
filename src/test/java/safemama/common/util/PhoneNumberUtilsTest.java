package safemama.common.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import safemama.common.exception.BusinessException;

/**
 * Tests unitaires de la normalisation des numéros burkinabè (+226).
 */
class PhoneNumberUtilsTest {

    @Test
    @DisplayName("Ajoute automatiquement +226 devant un numéro local de 8 chiffres")
    void shouldAddPrefixForLocal8Digits() {
        assertThat(PhoneNumberUtils.normalize("70123456")).isEqualTo("+22670123456");
    }

    @Test
    @DisplayName("Nettoie espaces, tirets et points avant normalisation")
    void shouldCleanSpacesDashesAndDots() {
        assertThat(PhoneNumberUtils.normalize(" 70 12-34.56 ")).isEqualTo("+22670123456");
        assertThat(PhoneNumberUtils.normalize("+226 70-12-34-56")).isEqualTo("+22670123456");
    }

    @Test
    @DisplayName("Accepte les formats 226XXXXXXXX et 00226XXXXXXXX")
    void shouldNormalizeInternationalPrefixes() {
        assertThat(PhoneNumberUtils.normalize("22670123456")).isEqualTo("+22670123456");
        assertThat(PhoneNumberUtils.normalize("0022670123456")).isEqualTo("+22670123456");
    }

    @Test
    @DisplayName("Rejette un numéro vide ou au format invalide")
    void shouldRejectInvalidPhoneNumbers() {
        assertThatThrownBy(() -> PhoneNumberUtils.normalize(null))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> PhoneNumberUtils.normalize("   "))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> PhoneNumberUtils.normalize("70123"))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> PhoneNumberUtils.normalize("+33612345678"))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> PhoneNumberUtils.normalize("70ABCDEF"))
                .isInstanceOf(BusinessException.class);
    }
}