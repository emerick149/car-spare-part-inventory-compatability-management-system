package com.carspares.inventory.security;

import com.carspares.inventory.model.Account;
import com.carspares.inventory.model.AccountRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;

import java.util.Collection;

import static org.junit.jupiter.api.Assertions.*;

/**
 * WHITE-BOX unit tests for {@link AccountPrincipal}.
 *
 * Coverage strategy
 * -----------------
 * getAuthorities()
 *   Branch 1: account with CUSTOMER role → single authority "ROLE_CUSTOMER"
 *   Branch 2: account with ADMIN role    → single authority "ROLE_ADMIN"
 *
 * UserDetails contract methods
 *   getPassword()           → returns passwordHash
 *   getUsername()           → returns email
 *   isAccountNonExpired()   → always true
 *   isAccountNonLocked()    → always true
 *   isCredentialsNonExpired()→ always true
 *   isEnabled()             → always true
 *
 * account() accessor
 *   → returns the wrapped Account unchanged
 */
@DisplayName("AccountPrincipal – white-box unit tests")
class AccountPrincipalTest {

    private static Account makeAccount(AccountRole role) {
        return new Account("Test User", "test@example.com", "hashed-password", role);
    }

    // ------------------------------------------------------------------ //
    //  getAuthorities                                                      //
    // ------------------------------------------------------------------ //

    @Nested
    @DisplayName("getAuthorities()")
    class GetAuthorities {

        @Test
        @DisplayName("WB-AP-01: CUSTOMER account yields exactly one authority ROLE_CUSTOMER")
        void customerYieldsRoleCustomer() {
            AccountPrincipal principal = new AccountPrincipal(makeAccount(AccountRole.CUSTOMER));

            Collection<? extends GrantedAuthority> authorities = principal.getAuthorities();

            assertEquals(1, authorities.size());
            assertEquals("ROLE_CUSTOMER",
                    authorities.iterator().next().getAuthority());
        }

        @Test
        @DisplayName("WB-AP-02: ADMIN account yields exactly one authority ROLE_ADMIN")
        void adminYieldsRoleAdmin() {
            AccountPrincipal principal = new AccountPrincipal(makeAccount(AccountRole.ADMIN));

            Collection<? extends GrantedAuthority> authorities = principal.getAuthorities();

            assertEquals(1, authorities.size());
            assertEquals("ROLE_ADMIN",
                    authorities.iterator().next().getAuthority());
        }

        @Test
        @DisplayName("WB-AP-03: authority string is prefixed with ROLE_ (not bare role name)")
        void authorityStringIncludesRolePrefix() {
            AccountPrincipal principal = new AccountPrincipal(makeAccount(AccountRole.CUSTOMER));

            String authority = principal.getAuthorities().iterator().next().getAuthority();

            assertTrue(authority.startsWith("ROLE_"),
                    "Authority must start with ROLE_ prefix but was: " + authority);
        }
    }

    // ------------------------------------------------------------------ //
    //  UserDetails contract                                                //
    // ------------------------------------------------------------------ //

    @Nested
    @DisplayName("UserDetails contract methods")
    class UserDetailsContract {

        @Test
        @DisplayName("WB-AP-04: getPassword() returns the account's passwordHash")
        void getPasswordReturnsPasswordHash() {
            Account account = new Account("User", "u@example.com", "bcrypt-hash-value", AccountRole.CUSTOMER);
            AccountPrincipal principal = new AccountPrincipal(account);

            assertEquals("bcrypt-hash-value", principal.getPassword());
        }

        @Test
        @DisplayName("WB-AP-05: getUsername() returns the account's email")
        void getUsernameReturnsEmail() {
            Account account = new Account("User", "user@example.com", "hash", AccountRole.CUSTOMER);
            AccountPrincipal principal = new AccountPrincipal(account);

            assertEquals("user@example.com", principal.getUsername());
        }

        @Test
        @DisplayName("WB-AP-06: isAccountNonExpired() always returns true")
        void isAccountNonExpiredAlwaysTrue() {
            AccountPrincipal principal = new AccountPrincipal(makeAccount(AccountRole.CUSTOMER));
            assertTrue(principal.isAccountNonExpired());
        }

        @Test
        @DisplayName("WB-AP-07: isAccountNonLocked() always returns true")
        void isAccountNonLockedAlwaysTrue() {
            AccountPrincipal principal = new AccountPrincipal(makeAccount(AccountRole.CUSTOMER));
            assertTrue(principal.isAccountNonLocked());
        }

        @Test
        @DisplayName("WB-AP-08: isCredentialsNonExpired() always returns true")
        void isCredentialsNonExpiredAlwaysTrue() {
            AccountPrincipal principal = new AccountPrincipal(makeAccount(AccountRole.CUSTOMER));
            assertTrue(principal.isCredentialsNonExpired());
        }

        @Test
        @DisplayName("WB-AP-09: isEnabled() always returns true")
        void isEnabledAlwaysTrue() {
            AccountPrincipal principal = new AccountPrincipal(makeAccount(AccountRole.CUSTOMER));
            assertTrue(principal.isEnabled());
        }
    }

    // ------------------------------------------------------------------ //
    //  account() record accessor                                           //
    // ------------------------------------------------------------------ //

    @Nested
    @DisplayName("account() accessor")
    class AccountAccessor {

        @Test
        @DisplayName("WB-AP-10: account() returns the exact Account instance passed to constructor")
        void accountReturnsWrappedInstance() {
            Account account = makeAccount(AccountRole.ADMIN);
            AccountPrincipal principal = new AccountPrincipal(account);

            assertSame(account, principal.account());
        }

        @Test
        @DisplayName("WB-AP-11: principal wraps customer account with correct role")
        void principalWrapsCorrectRole() {
            Account account = makeAccount(AccountRole.CUSTOMER);
            AccountPrincipal principal = new AccountPrincipal(account);

            assertEquals(AccountRole.CUSTOMER, principal.account().getRole());
        }
    }
}
