package com.prizm.campaign;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Pins the JSON shape the storefront relies on. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class VoucherControllerTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void limitRejectionCarriesReasonCode() throws Exception {
        // user-99 is already at the limit on campaign 1.
        mvc.perform(post("/vouchers/RAYA-0001/redeem").param("userId", "user-99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value("FAILED"))
                .andExpect(jsonPath("$.reason").value("USER_LIMIT_REACHED"))
                .andExpect(jsonPath("$.message").value(
                        "Redemption limit reached: a user may redeem at most 2 voucher(s) in this campaign"));
    }

    @Test
    void successHasNullReason() throws Exception {
        mvc.perform(post("/vouchers/RAYA-0001/redeem").param("userId", "new-user"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value("OK"))
                .andExpect(jsonPath("$.reason").doesNotExist());
    }
}
