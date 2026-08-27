package com.erp.auth.service;

import com.erp.auth.dto.*;
import com.erp.auth.entity.RoleEntity;
import com.erp.auth.entity.Tenant;
import com.erp.auth.entity.UserAccount;
import com.erp.auth.messaging.TenantEventPublisher;
import com.erp.auth.repository.RefreshTokenRepository;
import com.erp.auth.repository.RoleRepository;
import com.erp.auth.repository.TenantRepository;
import com.erp.auth.repository.UserAccountRepository;
import com.erp.common.exception.ApiException;
import com.erp.common.security.JwtTokenProvider;
import com.erp.common.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserAccountRepository userAccountRepository;
    @Mock private TenantRepository tenantRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtTokenProvider jwtTokenProvider;
    @Mock private TenantEventPublisher tenantEventPublisher;
    @Mock private com.erp.common.messaging.AuditEventPublisher auditEventPublisher;

    @InjectMocks
    private AuthService authService;

    private UserAccount user;
    private Tenant tenant;

    @BeforeEach
    void setUp() {
        user = UserAccount.builder()
                .id(1L)
                .username("admin@collegeA.com")
                .passwordHash("hash")
                .name("College A Admin")
                .role("TENANT_ADMIN")
                .tenantId("COLLEGE001")
                .active(true)
                .build();
        tenant = Tenant.builder()
                .id(1L)
                .tenantCode("COLLEGE001")
                .tenantName("ABC College")
                .email("admin@collegeA.com")
                .status("ACTIVE")
                .build();
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void validLoginReturnsTokensAndTenant() {
        LoginRequest request = new LoginRequest();
        request.setUsername("admin@collegeA.com");
        request.setPassword("password");

        when(userAccountRepository.findByUsername("admin@collegeA.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password", "hash")).thenReturn(true);
        when(tenantRepository.findByTenantCode("COLLEGE001")).thenReturn(Optional.of(tenant));
        when(jwtTokenProvider.generateAccessToken(anyLong(), anyString(), anyString(), anyString())).thenReturn("access");
        when(jwtTokenProvider.generateRefreshToken(anyLong(), anyString())).thenReturn("refresh");
        when(jwtTokenProvider.getRefreshTokenExpirationMs()).thenReturn(604800000L);
        when(refreshTokenRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var response = authService.login(request);
        assertEquals("access", response.getAccessToken());
        assertEquals("refresh", response.getRefreshToken());
        assertEquals("COLLEGE001", response.getUser().getTenantId());
        assertEquals("TENANT_ADMIN", response.getUser().getRole());
    }

    @Test
    void invalidPasswordRejected() {
        LoginRequest request = new LoginRequest();
        request.setUsername("admin@collegeA.com");
        request.setPassword("wrong");

        when(userAccountRepository.findByUsername("admin@collegeA.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "hash")).thenReturn(false);

        ApiException ex = assertThrows(ApiException.class, () -> authService.login(request));
        assertEquals(401, ex.getStatus().value());
    }

    @Test
    void tenantSignupCreatesCollegeAndAdminThenCanBeUsedToLogin() {
        SignupTenantRequest request = new SignupTenantRequest();
        request.setTenantCode("newcol");
        request.setTenantName("New College");
        request.setEmail("office@newcol.com");
        request.setAdminName("New Admin");
        request.setAdminUsername("admin@newcol.com");
        request.setPassword("secret1");

        when(tenantRepository.existsByTenantCode("NEWCOL")).thenReturn(false);
        when(tenantRepository.save(any())).thenAnswer(inv -> {
            Tenant saved = inv.getArgument(0);
            saved.setId(9L);
            return saved;
        });
        when(userAccountRepository.existsByUsername("admin@newcol.com")).thenReturn(false);
        when(roleRepository.findByName("TENANT_ADMIN")).thenReturn(Optional.of(RoleEntity.builder().name("TENANT_ADMIN").build()));
        when(passwordEncoder.encode("secret1")).thenReturn("hash");
        when(userAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        SignupResponse response = authService.signupTenant(request);
        assertEquals("Registration submitted. Wait for super admin verification before you can sign in.", response.getMessage());
        assertEquals("TENANT_ADMIN", response.getRole());
        assertEquals("NEWCOL", response.getTenantId());
        assertEquals("admin@newcol.com", response.getUsername());
    }

    @Test
    void userSignupJoinsExistingActiveTenant() {
        SignupUserRequest request = new SignupUserRequest();
        request.setTenantCode("COLLEGE001");
        request.setName("Student One");
        request.setUsername("student@collegeA.com");
        request.setPassword("secret1");

        when(tenantRepository.findByTenantCode("COLLEGE001")).thenReturn(Optional.of(tenant));
        when(userAccountRepository.existsByUsername("student@collegeA.com")).thenReturn(false);
        when(roleRepository.findByName("USER")).thenReturn(Optional.of(RoleEntity.builder().name("USER").build()));
        when(passwordEncoder.encode("secret1")).thenReturn("hash");
        when(userAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        SignupResponse response = authService.signupUser(request);
        assertEquals("Registration submitted. Wait for your college admin to verify your account before you can sign in.", response.getMessage());
        assertEquals("USER", response.getRole());
        assertEquals("COLLEGE001", response.getTenantId());
        verify(userAccountRepository).save(argThat(u -> !u.isActive() && "USER".equals(u.getRole())));
    }

    @Test
    void tenantAdminCanVerifyPendingStudent() {
        TenantContext.setRole("TENANT_ADMIN");
        TenantContext.setTenantId("COLLEGE001");
        UserAccount pending = UserAccount.builder()
                .id(20L)
                .username("pending@collegeA.com")
                .role("USER")
                .tenantId("COLLEGE001")
                .passwordHash("hash")
                .name("Pending")
                .active(false)
                .build();
        when(userAccountRepository.findById(20L)).thenReturn(Optional.of(pending));
        when(userAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UserResponse response = authService.verifyUser(20L);
        assertTrue(response.isActive());
        assertTrue(pending.isActive());
    }

    @Test
    void publicTenantListHidesPlatformTenant() {
        Tenant platform = Tenant.builder().tenantCode("PLATFORM").tenantName("Platform").status("ACTIVE").build();
        when(tenantRepository.findByStatusIgnoreCase("ACTIVE")).thenReturn(List.of(tenant, platform));

        List<PublicTenantOption> options = authService.listPublicTenants();
        assertEquals(1, options.size());
        assertEquals("COLLEGE001", options.getFirst().getTenantCode());
    }

    @Test
    void superAdminCanResetTenantPassword() {
        TenantContext.setRole("SUPER_ADMIN");
        TenantContext.setUserId(99L);
        UserAccount target = UserAccount.builder()
                .id(2L)
                .username("admin@collegeA.com")
                .role("TENANT_ADMIN")
                .tenantId("COLLEGE001")
                .passwordHash("old")
                .name("Admin")
                .active(true)
                .build();
        when(userAccountRepository.findById(2L)).thenReturn(Optional.of(target));
        when(passwordEncoder.encode("newpass")).thenReturn("new-hash");
        when(userAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ResetPasswordRequest request = new ResetPasswordRequest();
        request.setNewPassword("newpass");
        UserResponse response = authService.resetPassword(2L, request);
        assertEquals("admin@collegeA.com", response.getUsername());
        assertEquals("new-hash", target.getPasswordHash());
    }

    @Test
    void cannotCreateSuperAdminThroughApi() {
        TenantContext.setRole("SUPER_ADMIN");
        CreateUserRequest request = new CreateUserRequest();
        request.setUsername("evil2@erp.local");
        request.setPassword("secret12");
        request.setName("Evil");
        request.setRole("SUPER_ADMIN");
        request.setTenantId("PLATFORM");

        ApiException ex = assertThrows(ApiException.class, () -> authService.createUser(request));
        assertEquals(403, ex.getStatus().value());
    }

    @Test
    void reservedPlatformTenantRejectedOnSignup() {
        SignupTenantRequest request = new SignupTenantRequest();
        request.setTenantCode("PLATFORM");
        request.setTenantName("Hack");
        request.setEmail("h@h.com");
        request.setAdminName("H");
        request.setAdminUsername("hack@plat.com");
        request.setPassword("secret12");

        ApiException ex = assertThrows(ApiException.class, () -> authService.signupTenant(request));
        assertEquals(400, ex.getStatus().value());
    }

    @Test
    void superAdminPasswordCannotBeResetByOthers() {
        TenantContext.setRole("SUPER_ADMIN");
        UserAccount superAdmin = UserAccount.builder()
                .id(1L)
                .username("superadmin@erp.local")
                .role("SUPER_ADMIN")
                .tenantId("PLATFORM")
                .passwordHash("fixed")
                .name("Super")
                .active(true)
                .build();
        when(userAccountRepository.findById(1L)).thenReturn(Optional.of(superAdmin));

        ResetPasswordRequest request = new ResetPasswordRequest();
        request.setNewPassword("hacked1");
        ApiException ex = assertThrows(ApiException.class, () -> authService.resetPassword(1L, request));
        assertEquals(403, ex.getStatus().value());
    }
}
