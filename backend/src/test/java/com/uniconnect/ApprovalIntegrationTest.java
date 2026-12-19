package com.uniconnect;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import java.util.Map;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@TestPropertySource(properties = "app.approval-required=true")
class ApprovalIntegrationTest extends BaseIntegrationTest {
    @Test void pendingStudentsCannotAccessUntilApprovedAndRevocationStopsTokens() throws Exception {
        String email = "pending@klu.ac.in";
        var payload = Map.of("fullName", "Pending Student", "universityId", "KLU-APP-1",
                "email", email, "password", "Test@12345", "confirmPassword", "Test@12345",
                "department", "CSE", "academicYear", "3rd Year");
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.token").doesNotExist());
        long id = findUser(email).getId();
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", email, "password", "Test@12345"))))
                .andExpect(status().isForbidden());
        String admin = createAdminAndLogin("approval.admin@klu.ac.in");
        mockMvc.perform(put("/api/admin/users/" + id + "/approval").header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content("{\"approved\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.approved").value(true));
        String student = login(email, "Test@12345");
        mockMvc.perform(get("/api/dashboard").header("Authorization", bearer(student))).andExpect(status().isOk());
        mockMvc.perform(put("/api/admin/users/" + id + "/approval").header("Authorization", bearer(student))
                .contentType(MediaType.APPLICATION_JSON).content("{\"approved\":false}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/admin/users/" + id + "/approval").header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content("{\"approved\":false}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/dashboard").header("Authorization", bearer(student))).andExpect(status().isUnauthorized());
    }
}
