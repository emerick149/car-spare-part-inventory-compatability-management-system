package com.carspares.inventory.security;

import com.carspares.inventory.model.Account;
import com.carspares.inventory.model.AccountRole;
import com.carspares.inventory.repository.AccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * WHITE-BOX unit tests for {@link AccountDetailsService}.
 *
 * Coverage strategy
 * -----------------
 * loadUserByUsername(email)
 *   Branch 1: account found     → returns AccountPrincipal wrapping the account
 *   Branch 2: account not found → throws UsernameNotFoundException
 *   Branch 3: lookup delegates to findByEmailIgnoreCase (case-insensitive contract)
 *   Branch 4: returned UserDetails has correct username and password
 */
@DisplayName("AccountDetailsService – white-box unit tests")
class AccountDetailsServiceTest {

    private AccountRepository accounts;
    private AccountDetailsService service;

    @BeforeEach
    void setUp() {
        accounts = mock(AccountRepository.class);
        service  = new AccountDetailsService(accounts);
    }

    // ------------------------------------------------------------------ //
    //  loadUserByUsername – found branch                                   //
    // ------------------------------------------------------------------ //

    @Nested
    @DisplayName("loadUserByUsername() – account found")
    class AccountFound {

        @Test
        @DisplayName("WB-ADS-01: returns AccountPrincipal when account exists")
        void returnsAccountPrincipalWhenFound() {
            Account account = new Account("Alice", "alice@example.com", "hashed", AccountRole.CUSTOMER);
            when(accounts.findByEmailIgnoreCase("alice@example.com"))
                    .thenReturn(Optional.of(account));

            UserDetails result = service.loadUserByUsername("alice@example.com");

            assertInstanceOf(AccountPrincipal.class, result);
            assertSame(account, ((AccountPrincipal) result).account());
        }

        @Test
        @DisplayName("WB-ADS-02: returned UserDetails has email as username")
        void returnedUserDetailsHasEmailAsUsername() {
            Account account = new Account("Bob", "bob@example.com", "hashed", AccountRole.CUSTOMER);
            when(accounts.findByEmailIgnoreCase("bob@example.com"))
                    .thenReturn(Optional.of(account));

            UserDetails result = service.loadUserByUsername("bob@example.com");

            assertEquals("bob@example.com", result.getUsername());
        }

        @Test
        @DisplayName("WB-ADS-03: returned UserDetails has the account's passwordHash as password")
        void returnedUserDetailsHasPasswordHash() {
            Account account = new Account("Carol", "carol@example.com", "$2a$bcrypt", AccountRole.CUSTOMER);
            when(accounts.findByEmailIgnoreCase("carol@example.com"))
                    .thenReturn(Optional.of(account));

            UserDetails result = service.loadUserByUsername("carol@example.com");

            assertEquals("$2a$bcrypt", result.getPassword());
        }

        @Test
        @DisplayName("WB-ADS-04: ADMIN account returns principal with ROLE_ADMIN authority")
        void adminAccountReturnsPrincipalWithAdminAuthority() {
            Account account = new Account("Admin", "admin@example.com", "hashed", AccountRole.ADMIN);
            when(accounts.findByEmailIgnoreCase("admin@example.com"))
                    .thenReturn(Optional.of(account));

            UserDetails result = service.loadUserByUsername("admin@example.com");

            String authority = result.getAuthorities().iterator().next().getAuthority();
            assertEquals("ROLE_ADMIN", authority);
        }
    }

    // ------------------------------------------------------------------ //
    //  loadUserByUsername – not found branch                              //
    // ------------------------------------------------------------------ //

    @Nested
    @DisplayName("loadUserByUsername() – account not found")
    class AccountNotFound {

        @Test
        @DisplayName("WB-ADS-05: throws UsernameNotFoundException when account does not exist")
        void throwsUsernameNotFoundExceptionWhenMissing() {
            when(accounts.findByEmailIgnoreCase("unknown@example.com"))
                    .thenReturn(Optional.empty());

            assertThrows(UsernameNotFoundException.class,
                    () -> service.loadUserByUsername("unknown@example.com"));
        }

        @Test
        @DisplayName("WB-ADS-06: exception message is non-null when account not found")
        void exceptionMessageNonNull() {
            when(accounts.findByEmailIgnoreCase("missing@example.com"))
                    .thenReturn(Optional.empty());

            UsernameNotFoundException ex = assertThrows(UsernameNotFoundException.class,
                    () -> service.loadUserByUsername("missing@example.com"));
            assertNotNull(ex.getMessage());
        }
    }

    // ------------------------------------------------------------------ //
    //  Delegation contract                                                 //
    // ------------------------------------------------------------------ //

    @Nested
    @DisplayName("Repository delegation")
    class RepositoryDelegation {

        @Test
        @DisplayName("WB-ADS-07: delegates to findByEmailIgnoreCase with the exact email provided")
        void delegatesToFindByEmailIgnoreCase() {
            when(accounts.findByEmailIgnoreCase("test@example.com"))
                    .thenReturn(Optional.of(
                            new Account("T", "test@example.com", "hash", AccountRole.CUSTOMER)));

            service.loadUserByUsername("test@example.com");

            verify(accounts, times(1)).findByEmailIgnoreCase("test@example.com");
            verifyNoMoreInteractions(accounts);
        }

        @Test
        @DisplayName("WB-ADS-08: no other repository method is called during load")
        void noOtherRepositoryMethodCalled() {
            when(accounts.findByEmailIgnoreCase("test@example.com"))
                    .thenReturn(Optional.of(
                            new Account("T", "test@example.com", "hash", AccountRole.CUSTOMER)));

            service.loadUserByUsername("test@example.com");

            verify(accounts).findByEmailIgnoreCase("test@example.com");
            verifyNoMoreInteractions(accounts);
        }
    }
}
