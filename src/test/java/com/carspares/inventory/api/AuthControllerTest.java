package com.carspares.inventory.api;

import com.carspares.inventory.model.Account;
import com.carspares.inventory.model.AccountRole;
import com.carspares.inventory.repository.AccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * BLACK-BOX integration tests for {@link AuthController}.
 *
 * Tests treat the controller as a black box: only HTTP inputs and outputs
 * are observed — no access to internal state or implementation details.
 *
 * Scenarios covered
 * -----------------
 * GET  /api/auth/csrf         → always returns a token
 * GET  /api/auth/me           → anonymous vs authenticated
 * POST /api/auth/register     → happy path, duplicate email, validation errors,
 *                               password length bounds
 * POST /api/auth/login        → happy path, wrong password, unknown email,
 *                               role mismatch guard, password too long
 * POST /api/auth/logout       → clears session
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("AuthController – black-box integration tests")
class AuthControllerTest {

    @Autowired MockMvc mvc;
    @Autowired AccountRepository accountRepository;
    @Autowired PasswordEncoder passwordEncoder;

    // ------------------------------------------------------------------ //
    //  Shared helpers                                                      //
    // ------------------------------------------------------------------ //

    /** Fetches a fresh CSRF token and returns it. */
    private String fetchCsrfToken() throws Exception {
        MvcResult result = mvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn();
        String body = result.getResponse().getContentAsString();
        // extract token from {"token":"<value>"}
        return body.replaceAll(".*\"token\":\"([^\"]+)\".*", "$1");
    }

    /** Performs a full login and returns the session for subsequent requests. */
    private MockHttpSession loginAs(String email, String password) throws Exception {
        String csrf = fetchCsrfToken();
        MvcResult result = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-XSRF-TOKEN", csrf)
                        .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf))
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    /** Creates a customer account directly in the DB (bypasses the API). */
    private Account seedCustomer(String email, String rawPassword) {
        return accountRepository.save(
                new Account("Test User", email, passwordEncoder.encode(rawPassword), AccountRole.CUSTOMER));
    }

    /** Creates an admin account directly in the DB. */
    private Account seedAdmin(String email, String rawPassword) {
        return accountRepository.save(
                new Account("Administrator", email, passwordEncoder.encode(rawPassword), AccountRole.ADMIN));
    }

    // ================================================================== //
    //  GET /api/auth/csrf                                                  //
    // ================================================================== //

    @Nested
    @DisplayName("GET /api/auth/csrf")
    class CsrfEndpoint {

        @Test
        @DisplayName("BB-AUTH-01: returns 200 with a non-blank token for anonymous request")
        void returnsTokenForAnonymous() throws Exception {
            mvc.perform(get("/api/auth/csrf"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.token").isNotEmpty());
        }
    }

    // ================================================================== //
    //  GET /api/auth/me                                                    //
    // ================================================================== //

    @Nested
    @DisplayName("GET /api/auth/me")
    class MeEndpoint {

        @Test
        @DisplayName("BB-AUTH-02: anonymous request returns authenticated=false")
        void anonymousReturnsFalse() throws Exception {
            mvc.perform(get("/api/auth/me"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.authenticated").value(false));
        }

        @Test
        @DisplayName("BB-AUTH-03: authenticated customer returns correct profile")
        void authenticatedCustomerReturnsProfile() throws Exception {
            seedCustomer("me@example.com", "securePass1!");
            MockHttpSession session = loginAs("me@example.com", "securePass1!");

            mvc.perform(get("/api/auth/me").session(session))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.authenticated").value(true))
                    .andExpect(jsonPath("$.email").value("me@example.com"))
                    .andExpect(jsonPath("$.role").value("CUSTOMER"));
        }

        @Test
        @DisplayName("BB-AUTH-04: authenticated admin returns role ADMIN")
        void authenticatedAdminReturnsAdminRole() throws Exception {
            seedAdmin("admin@example.com", "adminPass99!");
            MockHttpSession session = loginAs("admin@example.com", "adminPass99!");

            mvc.perform(get("/api/auth/me").session(session))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.role").value("ADMIN"));
        }
    }

    // ================================================================== //
    //  POST /api/auth/register                                             //
    // ================================================================== //

    @Nested
    @DisplayName("POST /api/auth/register")
    class Register {

        private String csrf;

        @BeforeEach
        void fetchCsrf() throws Exception {
            csrf = fetchCsrfToken();
        }

        private org.springframework.test.web.servlet.ResultActions doRegister(String body) throws Exception {
            return mvc.perform(post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-XSRF-TOKEN", csrf)
                    .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf))
                    .content(body));
        }

        @Test
        @DisplayName("BB-REG-01: valid registration returns 201 with CUSTOMER role")
        void validRegistrationReturns201() throws Exception {
            doRegister("{\"name\":\"Alice\",\"email\":\"alice@example.com\",\"password\":\"password123\"}")
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.authenticated").value(true))
                    .andExpect(jsonPath("$.email").value("alice@example.com"))
                    .andExpect(jsonPath("$.role").value("CUSTOMER"))
                    .andExpect(jsonPath("$.id").isNumber());
        }

        @Test
        @DisplayName("BB-REG-02: email is normalised to lowercase on registration")
        void emailNormalisedToLowercase() throws Exception {
            doRegister("{\"name\":\"Bob\",\"email\":\"BOB@EXAMPLE.COM\",\"password\":\"password456\"}")
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.email").value("bob@example.com"));
        }

        @Test
        @DisplayName("BB-REG-03: duplicate email returns 409")
        void duplicateEmailReturns409() throws Exception {
            seedCustomer("dup@example.com", "somepassword1");

            doRegister("{\"name\":\"Dup\",\"email\":\"dup@example.com\",\"password\":\"somepassword1\"}")
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("BB-REG-04: duplicate email is case-insensitive (409)")
        void duplicateEmailCaseInsensitive() throws Exception {
            seedCustomer("case@example.com", "somepassword1");

            doRegister("{\"name\":\"Case\",\"email\":\"CASE@EXAMPLE.COM\",\"password\":\"somepassword1\"}")
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("BB-REG-05: missing name returns 400")
        void missingNameReturns400() throws Exception {
            doRegister("{\"email\":\"noname@example.com\",\"password\":\"password123\"}")
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("BB-REG-06: blank name returns 400")
        void blankNameReturns400() throws Exception {
            doRegister("{\"name\":\"   \",\"email\":\"blank@example.com\",\"password\":\"password123\"}")
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("BB-REG-07: invalid email format returns 400")
        void invalidEmailReturns400() throws Exception {
            doRegister("{\"name\":\"X\",\"email\":\"not-an-email\",\"password\":\"password123\"}")
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("BB-REG-08: password shorter than 10 characters returns 400")
        void passwordTooShortReturns400() throws Exception {
            doRegister("{\"name\":\"X\",\"email\":\"short@example.com\",\"password\":\"abc\"}")
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("BB-REG-09: password at exactly 10 characters succeeds")
        void passwordAtMinLengthSucceeds() throws Exception {
            doRegister("{\"name\":\"X\",\"email\":\"tenchar@example.com\",\"password\":\"1234567890\"}")
                    .andExpect(status().isCreated());
        }

        @Test
        @DisplayName("BB-REG-10: password longer than 72 bytes returns 400")
        void passwordOver72BytesReturns400() throws Exception {
            String longPass = "a".repeat(73);
            doRegister("{\"name\":\"X\",\"email\":\"longpass@example.com\",\"password\":\"" + longPass + "\"}")
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("BB-REG-11: missing password returns 400")
        void missingPasswordReturns400() throws Exception {
            doRegister("{\"name\":\"X\",\"email\":\"nopass@example.com\"}")
                    .andExpect(status().isBadRequest());
        }
    }

    // ================================================================== //
    //  POST /api/auth/login                                                //
    // ================================================================== //

    @Nested
    @DisplayName("POST /api/auth/login")
    class Login {

        private String csrf;

        @BeforeEach
        void setup() throws Exception {
            csrf = fetchCsrfToken();
            seedCustomer("customer@example.com", "mypassword1");
            seedAdmin("admin@example.com", "adminpassword1");
        }

        private org.springframework.test.web.servlet.ResultActions doLogin(String body) throws Exception {
            return mvc.perform(post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-XSRF-TOKEN", csrf)
                    .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf))
                    .content(body));
        }

        @Test
        @DisplayName("BB-LOGIN-01: valid credentials return 200 with authenticated=true")
        void validCredentialsReturn200() throws Exception {
            doLogin("{\"email\":\"customer@example.com\",\"password\":\"mypassword1\"}")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.authenticated").value(true))
                    .andExpect(jsonPath("$.role").value("CUSTOMER"));
        }

        @Test
        @DisplayName("BB-LOGIN-02: wrong password returns 401")
        void wrongPasswordReturns401() throws Exception {
            doLogin("{\"email\":\"customer@example.com\",\"password\":\"wrongpassword\"}")
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("BB-LOGIN-03: unknown email returns 401")
        void unknownEmailReturns401() throws Exception {
            doLogin("{\"email\":\"nobody@example.com\",\"password\":\"mypassword1\"}")
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("BB-LOGIN-04: customer trying to log in as ADMIN role is rejected (401)")
        void customerLoginWithAdminRoleRejected() throws Exception {
            doLogin("{\"email\":\"customer@example.com\",\"password\":\"mypassword1\",\"role\":\"ADMIN\"}")
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("BB-LOGIN-05: admin trying to log in as CUSTOMER role is rejected (401)")
        void adminLoginWithCustomerRoleRejected() throws Exception {
            doLogin("{\"email\":\"admin@example.com\",\"password\":\"adminpassword1\",\"role\":\"CUSTOMER\"}")
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("BB-LOGIN-06: admin login without role field succeeds")
        void adminLoginWithoutRoleFieldSucceeds() throws Exception {
            doLogin("{\"email\":\"admin@example.com\",\"password\":\"adminpassword1\"}")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.role").value("ADMIN"));
        }

        @Test
        @DisplayName("BB-LOGIN-07: login with matching role field succeeds")
        void loginWithMatchingRoleFieldSucceeds() throws Exception {
            doLogin("{\"email\":\"customer@example.com\",\"password\":\"mypassword1\",\"role\":\"CUSTOMER\"}")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.authenticated").value(true));
        }

        @Test
        @DisplayName("BB-LOGIN-08: password over 72 bytes returns 401 (not 500)")
        void passwordOver72BytesReturns401() throws Exception {
            String longPass = "a".repeat(73);
            doLogin("{\"email\":\"customer@example.com\",\"password\":\"" + longPass + "\"}")
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("BB-LOGIN-09: blank email returns 400")
        void blankEmailReturns400() throws Exception {
            doLogin("{\"email\":\"\",\"password\":\"mypassword1\"}")
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("BB-LOGIN-10: response does not expose passwordHash")
        void responseDoesNotExposePasswordHash() throws Exception {
            doLogin("{\"email\":\"customer@example.com\",\"password\":\"mypassword1\"}")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.passwordHash").doesNotExist())
                    .andExpect(jsonPath("$.password").doesNotExist());
        }
    }

    // ================================================================== //
    //  POST /api/auth/logout                                               //
    // ================================================================== //

    @Nested
    @DisplayName("POST /api/auth/logout")
    class Logout {

        @Test
        @DisplayName("BB-LOGOUT-01: logout returns 204 No Content")
        void logoutReturns204() throws Exception {
            seedCustomer("logout@example.com", "logoutPass1");
            MockHttpSession session = loginAs("logout@example.com", "logoutPass1");
            String csrf = fetchCsrfToken();

            mvc.perform(post("/api/auth/logout")
                            .session(session)
                            .header("X-XSRF-TOKEN", csrf)
                            .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf)))
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("BB-LOGOUT-02: after logout, /api/auth/me returns authenticated=false")
        void afterLogoutMeReturnsAnonymous() throws Exception {
            seedCustomer("postlogout@example.com", "logoutPass2");
            MockHttpSession session = loginAs("postlogout@example.com", "logoutPass2");
            String csrf = fetchCsrfToken();

            mvc.perform(post("/api/auth/logout")
                    .session(session)
                    .header("X-XSRF-TOKEN", csrf)
                    .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf)));

            mvc.perform(get("/api/auth/me").session(session))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.authenticated").value(false));
        }

        @Test
        @DisplayName("BB-LOGOUT-03: unauthenticated logout returns 204 (graceful)")
        void unauthenticatedLogoutIsGraceful() throws Exception {
            String csrf = fetchCsrfToken();

            mvc.perform(post("/api/auth/logout")
                            .header("X-XSRF-TOKEN", csrf)
                            .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf)))
                    .andExpect(status().isNoContent());
        }
    }

    // ================================================================== //
    //  Security guards on other endpoints                                  //
    // ================================================================== //

    @Nested
    @DisplayName("Security guards")
    class SecurityGuards {

        @Test
        @DisplayName("BB-SEC-01: unauthenticated POST /api/orders returns 401 JSON error")
        void unauthenticatedOrderReturns401() throws Exception {
            mvc.perform(post("/api/orders")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"items\":[]}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").isNotEmpty());
        }

        @Test
        @DisplayName("BB-SEC-02: unauthenticated GET /api/admin/customers returns 401")
        void unauthenticatedAdminReturns401() throws Exception {
            mvc.perform(get("/api/admin/customers"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("BB-SEC-03: customer accessing admin endpoint returns 403 JSON error")
        void customerAccessingAdminReturns403() throws Exception {
            seedCustomer("norole@example.com", "norolePass1");
            MockHttpSession session = loginAs("norole@example.com", "norolePass1");

            mvc.perform(get("/api/admin/customers").session(session))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.message").isNotEmpty());
        }

        @Test
        @DisplayName("BB-SEC-04: GET /api/parts is accessible without authentication")
        void getPartsPubliclyAccessible() throws Exception {
            mvc.perform(get("/api/parts"))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("BB-SEC-05: mutating request without CSRF token returns 403")
        void mutatingRequestWithoutCsrfReturns403() throws Exception {
            mvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"X\",\"email\":\"nocsrf@example.com\",\"password\":\"password123\"}"))
                    .andExpect(status().isForbidden());
        }
    }
}
