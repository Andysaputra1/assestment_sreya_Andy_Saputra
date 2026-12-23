package com.manajemenaset.admin;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AssetCodeTests {
    @Test
    void startsAtOneAndIncrementsWithAtLeastThreeDigits() {
        assertThat(AdminRepository.nextAssetCode("LT", null)).isEqualTo("LT-001");
        assertThat(AdminRepository.nextAssetCode("LT", "001")).isEqualTo("LT-002");
        assertThat(AdminRepository.nextAssetCode("HP", "9")).isEqualTo("HP-010");
        assertThat(AdminRepository.nextAssetCode("LT-PRO", "999")).isEqualTo("LT-PRO-1000");
    }
}
