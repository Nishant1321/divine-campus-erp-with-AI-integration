package com.erp.auth.service;

import com.erp.auth.dto.*;
import com.erp.auth.entity.RefreshToken;
import com.erp.auth.entity.Tenant;
import com.erp.auth.entity.UserAccount;
import com.erp.auth.messaging.TenantEventPublisher;
import com.erp.auth.repository.RefreshTokenRepository;
import com.erp.auth.repository.RoleRepository;
import com.erp.auth.repository.TenantRepository;
import com.erp.auth.repository.UserAccountRepository;
import com.erp.common.event.AuditEvent;
import com.erp.common.event.TenantEvent;
import com.erp.common.exception.Exceptions;
import com.erp.common.messaging.AuditEventPublisher;
import com.erp.common.security.JwtTokenProvider;
import com.erp.common.security.Role;
import com.erp.common.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserAccountRepository userAccountRepository;
    private final TenantRepository tenantRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final TenantEventPublisher tenantEventPublisher;
    private final AuditEventPublisher auditEventPublisher;

    @Transactional
    public AuthResponse login(LoginRequest request) {
        UserAccount user = userAccountRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> Exceptions.unauthorized("Invalid username or password"));

        if (!user.isActive()) {
            if (Role.USER.name().equals(user.getRole())) {
                throw Exceptions.forbidden("Your student account is awaiting verification by your college admin");
            }
            throw Exceptions.forbidden("User account is inactive");
        }

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw Exceptions.unauthorized("Invalid username or password");
        }

        Tenant tenant = tenantRepository.findByTenantCode(user.getTenantId())
                .orElseThrow(() -> Exceptions.unauthorized("Tenant not found"));

        if (!"ACTIVE".equalsIgnoreCase(tenant.getStatus()) && !Role.SUPER_ADMIN.name().equals(user.getRole())) {
            if ("PENDING".equalsIgnoreCase(tenant.getStatus())) {
                throw Exceptions.forbidden("Your college registration is awaiting super admin verification");
            }
            if ("REJECTED".equalsIgnoreCase(tenant.getStatus())) {
                throw Exceptions.forbidden("Your college registration was rejected by the super admin");
            }
            throw Exceptions.forbidden("Tenant is not active");
        }

        String accessToken = jwtTokenProvider.generateAccessToken(
                user.getId(), user.getUsername(), user.getTenantId(), user.getRole());
        String refreshTokenValue = jwtTokenProvider.generateRefreshToken(user.getId(), user.getUsername());

        refreshTokenRepository.save(RefreshToken.builder()
                .userId(user.getId())
                .token(refreshTokenValue)
                .expiresAt(Instant.now().plusMillis(jwtTokenProvider.getRefreshTokenExpirationMs()))
                .revoked(false)
                .build());

        log.info("User logged in userId={} tenant={}", user.getId(), user.getTenantId());

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshTokenValue)
                .user(AuthResponse.UserInfo.builder()
                        .id(user.getId())
                        .name(user.getName())
                        .role(user.getRole())
                        .tenantId(user.getTenantId())
                        .tenantName(tenant.getTenantName())
                        .username(user.getUsername())
                        .build())
                .build();
    }

    @Transactional
    public AuthResponse refresh(RefreshTokenRequest request) {
        RefreshToken stored = refreshTokenRepository.findByToken(request.getRefreshToken())
                .orElseThrow(() -> Exceptions.unauthorized("Invalid refresh token"));

        if (stored.isRevoked() || stored.getExpiresAt().isBefore(Instant.now())) {
            throw Exceptions.unauthorized("Refresh token expired or revoked");
        }

        if (!jwtTokenProvider.validateToken(request.getRefreshToken())) {
            throw Exceptions.unauthorized("Invalid refresh token");
        }

        UserAccount user = userAccountRepository.findById(stored.getUserId())
                .orElseThrow(() -> Exceptions.unauthorized("User not found"));

        if (!user.isActive()) {
            throw Exceptions.forbidden("User account is inactive");
        }

        Tenant tenant = tenantRepository.findByTenantCode(user.getTenantId())
                .orElseThrow(() -> Exceptions.unauthorized("Tenant not found"));

        if (!"ACTIVE".equalsIgnoreCase(tenant.getStatus()) && !Role.SUPER_ADMIN.name().equals(user.getRole())) {
            throw Exceptions.forbidden("Tenant is not active");
        }

        refreshTokenRepository.delete(stored);
        refreshTokenRepository.flush();

        String accessToken = jwtTokenProvider.generateAccessToken(
                user.getId(), user.getUsername(), user.getTenantId(), user.getRole());
        String newRefresh = jwtTokenProvider.generateRefreshToken(user.getId(), user.getUsername());

        refreshTokenRepository.save(RefreshToken.builder()
                .userId(user.getId())
                .token(newRefresh)
                .expiresAt(Instant.now().plusMillis(jwtTokenProvider.getRefreshTokenExpirationMs()))
                .revoked(false)
                .build());

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(newRefresh)
                .user(AuthResponse.UserInfo.builder()
                        .id(user.getId())
                        .name(user.getName())
                        .role(user.getRole())
                        .tenantId(user.getTenantId())
                        .tenantName(tenant.getTenantName())
                        .username(user.getUsername())
                        .build())
                .build();
    }

    @Transactional
    public SignupResponse signupTenant(SignupTenantRequest request) {
        String tenantCode = normalizeTenantCode(request.getTenantCode());
        assertNotReservedTenant(tenantCode);
        Tenant tenant = persistNewTenant(tenantCode, request.getTenantName(), request.getEmail(), "PENDING");
        persistUser(tenantCode, request.getAdminUsername(), request.getPassword(),
                request.getAdminName(), Role.TENANT_ADMIN, true);
        log.info("Tenant self-registered (pending verification) tenant={} admin={}",
                tenantCode, request.getAdminUsername());
        publishAudit("TENANT_SIGNUP", AuditEvent.CATEGORY_TENANT, tenantCode,
                request.getAdminUsername(), Role.TENANT_ADMIN.name(),
                "College signup pending verification: " + tenant.getTenantName(), tenant.getId());
        return SignupResponse.builder()
                .message("Registration submitted. Wait for super admin verification before you can sign in.")
                .username(request.getAdminUsername())
                .role(Role.TENANT_ADMIN.name())
                .tenantId(tenant.getTenantCode())
                .tenantName(tenant.getTenantName())
                .build();
    }

    @Transactional
    public SignupResponse signupUser(SignupUserRequest request) {
        String tenantCode = normalizeTenantCode(request.getTenantCode());
        assertNotReservedTenant(tenantCode);
        Tenant tenant = tenantRepository.findByTenantCode(tenantCode)
                .orElseThrow(() -> Exceptions.notFound("Tenant not found"));
        if (!"ACTIVE".equalsIgnoreCase(tenant.getStatus())) {
            throw Exceptions.forbidden("Tenant is not active");
        }
        UserAccount student = persistUser(
                tenantCode, request.getUsername(), request.getPassword(), request.getName(), Role.USER, false);
        log.info("Student self-registered (pending tenant verification) username={} tenant={}",
                request.getUsername(), tenantCode);
        publishAudit("STUDENT_SIGNUP", AuditEvent.CATEGORY_USER, tenantCode,
                request.getUsername(), Role.USER.name(),
                "Student signup pending verification: " + request.getName(), student.getId());
        return SignupResponse.builder()
                .message("Registration submitted. Wait for your college admin to verify your account before you can sign in.")
                .username(request.getUsername())
                .role(Role.USER.name())
                .tenantId(tenant.getTenantCode())
                .tenantName(tenant.getTenantName())
                .build();
    }

    @Transactional(readOnly = true)
    public List<PublicTenantOption> listPublicTenants() {
        return tenantRepository.findByStatusIgnoreCase("ACTIVE").stream()
                .filter(tenant -> !Role.SUPER_ADMIN.name().equalsIgnoreCase(tenant.getTenantCode())
                        && !"PLATFORM".equalsIgnoreCase(tenant.getTenantCode()))
                .map(tenant -> PublicTenantOption.builder()
                        .tenantCode(tenant.getTenantCode())
                        .tenantName(tenant.getTenantName())
                        .build())
                .toList();
    }

    @Transactional
    public TenantResponse createTenant(CreateTenantRequest request) {
        requireRole(Role.SUPER_ADMIN);

        String tenantCode = normalizeTenantCode(request.getTenantCode());
        assertNotReservedTenant(tenantCode);
        Tenant tenant = persistNewTenant(tenantCode, request.getTenantName(), request.getEmail(), "ACTIVE");

        boolean hasAdmin = notBlank(request.getAdminUsername())
                || notBlank(request.getAdminName())
                || notBlank(request.getAdminPassword());
        if (hasAdmin) {
            if (!notBlank(request.getAdminUsername()) || !notBlank(request.getAdminName())
                    || !notBlank(request.getAdminPassword())) {
                throw Exceptions.badRequest("adminUsername, adminName and adminPassword are all required");
            }
            persistUser(tenantCode, request.getAdminUsername(), request.getAdminPassword(),
                    request.getAdminName(), Role.TENANT_ADMIN, true);
        }

        publishAudit("TENANT_CREATED", AuditEvent.CATEGORY_TENANT, tenantCode,
                actorUsername(), actorRole(),
                "Tenant created by super admin: " + tenant.getTenantName(), tenant.getId());
        return toTenantResponse(tenant);
    }

    @Transactional
    public TenantResponse updateTenant(String tenantCode, UpdateTenantRequest request) {
        requireRole(Role.SUPER_ADMIN);
        Tenant tenant = tenantRepository.findByTenantCode(normalizeTenantCode(tenantCode))
                .orElseThrow(() -> Exceptions.notFound("Tenant not found"));
        if ("PLATFORM".equalsIgnoreCase(tenant.getTenantCode())) {
            throw Exceptions.forbidden("PLATFORM tenant cannot be modified");
        }
        tenant.setTenantName(request.getTenantName());
        tenant.setEmail(request.getEmail());
        Tenant saved = tenantRepository.save(tenant);
        publishAudit("TENANT_UPDATED", AuditEvent.CATEGORY_TENANT, saved.getTenantCode(),
                actorUsername(), actorRole(),
                "Tenant updated: " + saved.getTenantName(), saved.getId());
        return toTenantResponse(saved);
    }

    @Transactional
    public TenantResponse verifyTenant(String tenantCode) {
        requireRole(Role.SUPER_ADMIN);
        Tenant tenant = tenantRepository.findByTenantCode(normalizeTenantCode(tenantCode))
                .orElseThrow(() -> Exceptions.notFound("Tenant not found"));
        if ("PLATFORM".equalsIgnoreCase(tenant.getTenantCode())) {
            throw Exceptions.forbidden("PLATFORM tenant cannot be verified this way");
        }
        tenant.setStatus("ACTIVE");
        Tenant saved = tenantRepository.save(tenant);
        userAccountRepository.findByTenantId(saved.getTenantCode()).forEach(user -> {
            if (!user.isActive()) {
                user.setActive(true);
                userAccountRepository.save(user);
            }
        });
        tenantEventPublisher.publish(TenantEvent.of(
                TenantEvent.ACTIVATED, saved.getTenantCode(), saved.getTenantCode(), saved.getStatus()));
        publishAudit("TENANT_VERIFIED", AuditEvent.CATEGORY_TENANT, saved.getTenantCode(),
                actorUsername(), actorRole(),
                "College verified and activated: " + saved.getTenantName(), saved.getId());
        log.info("Tenant verified tenant={}", saved.getTenantCode());
        return toTenantResponse(saved);
    }

    @Transactional
    public TenantResponse rejectTenant(String tenantCode) {
        requireRole(Role.SUPER_ADMIN);
        Tenant tenant = tenantRepository.findByTenantCode(normalizeTenantCode(tenantCode))
                .orElseThrow(() -> Exceptions.notFound("Tenant not found"));
        if ("PLATFORM".equalsIgnoreCase(tenant.getTenantCode())) {
            throw Exceptions.forbidden("PLATFORM tenant cannot be rejected");
        }
        tenant.setStatus("REJECTED");
        Tenant saved = tenantRepository.save(tenant);
        userAccountRepository.findByTenantId(saved.getTenantCode()).forEach(user -> {
            user.setActive(false);
            userAccountRepository.save(user);
            refreshTokenRepository.deleteByUserId(user.getId());
        });
        tenantEventPublisher.publish(TenantEvent.of(
                TenantEvent.DEACTIVATED, saved.getTenantCode(), saved.getTenantCode(), saved.getStatus()));
        publishAudit("TENANT_REJECTED", AuditEvent.CATEGORY_TENANT, saved.getTenantCode(),
                actorUsername(), actorRole(),
                "College registration rejected: " + saved.getTenantName(), saved.getId());
        log.info("Tenant rejected tenant={}", saved.getTenantCode());
        return toTenantResponse(saved);
    }

    @Transactional
    public void deleteTenant(String tenantCode) {
        requireRole(Role.SUPER_ADMIN);
        String code = normalizeTenantCode(tenantCode);
        assertNotReservedTenant(code);
        Tenant tenant = tenantRepository.findByTenantCode(code)
                .orElseThrow(() -> Exceptions.notFound("Tenant not found"));
        List<UserAccount> users = userAccountRepository.findByTenantId(code);
        for (UserAccount user : users) {
            refreshTokenRepository.deleteByUserId(user.getId());
            userAccountRepository.delete(user);
        }
        Long tenantPk = tenant.getId();
        String tenantName = tenant.getTenantName();
        tenantRepository.delete(tenant);
        tenantEventPublisher.publish(TenantEvent.of(
                TenantEvent.DEACTIVATED, code, code, "DELETED"));
        publishAudit("TENANT_DELETED", AuditEvent.CATEGORY_TENANT, code,
                actorUsername(), actorRole(),
                "Tenant deleted: " + tenantName, tenantPk);
        log.info("Tenant deleted tenant={}", code);
    }

    @Transactional
    public TenantResponse updateTenantStatus(String tenantCode, String status) {
        requireRole(Role.SUPER_ADMIN);

        Tenant tenant = tenantRepository.findByTenantCode(tenantCode)
                .orElseThrow(() -> Exceptions.notFound("Tenant not found"));

        tenant.setStatus(status.toUpperCase());
        Tenant saved = tenantRepository.save(tenant);

        String eventType = "ACTIVE".equalsIgnoreCase(status) ? TenantEvent.ACTIVATED : TenantEvent.DEACTIVATED;
        tenantEventPublisher.publish(TenantEvent.of(eventType, saved.getTenantCode(), saved.getTenantCode(), saved.getStatus()));
        publishAudit("TENANT_STATUS_" + saved.getStatus(), AuditEvent.CATEGORY_TENANT, saved.getTenantCode(),
                actorUsername(), actorRole(),
                "Tenant status set to " + saved.getStatus() + ": " + saved.getTenantName(), saved.getId());

        return toTenantResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<TenantResponse> listTenants() {
        requireRole(Role.SUPER_ADMIN);
        return tenantRepository.findAll().stream().map(this::toTenantResponse).toList();
    }

    @Transactional(readOnly = true)
    public TenantStatsResponse tenantStats() {
        requireRole(Role.SUPER_ADMIN);
        List<TenantStatsResponse.StatusCount> byStatus = tenantRepository.countGroupedByStatusExcludingPlatform()
                .stream()
                .map(row -> TenantStatsResponse.StatusCount.builder()
                        .status(String.valueOf(row[0]))
                        .count(((Number) row[1]).longValue())
                        .build())
                .toList();

        long active = byStatus.stream().filter(s -> "ACTIVE".equalsIgnoreCase(s.getStatus()))
                .mapToLong(TenantStatsResponse.StatusCount::getCount).sum();
        long pending = byStatus.stream().filter(s -> "PENDING".equalsIgnoreCase(s.getStatus()))
                .mapToLong(TenantStatsResponse.StatusCount::getCount).sum();
        long rejected = byStatus.stream().filter(s -> "REJECTED".equalsIgnoreCase(s.getStatus()))
                .mapToLong(TenantStatsResponse.StatusCount::getCount).sum();

        return TenantStatsResponse.builder()
                .totalTenants(tenantRepository.countExcludingPlatform())
                .activeTenants(active)
                .pendingTenants(pending)
                .rejectedTenants(rejected)
                .byStatus(byStatus)
                .build();
    }

    @Transactional
    public UserResponse createUser(CreateUserRequest request) {
        String currentRole = TenantContext.getRole();
        if (currentRole == null) {
            throw Exceptions.unauthorized("Authentication required");
        }

        Role roleEnum;
        try {
            roleEnum = Role.valueOf(request.getRole());
        } catch (IllegalArgumentException ex) {
            throw Exceptions.badRequest("Invalid role");
        }

        if (roleEnum == Role.SUPER_ADMIN) {
            throw Exceptions.forbidden("SUPER_ADMIN accounts cannot be created through this API");
        }

        if (roleRepository.findByName(roleEnum.name()).isEmpty()) {
            throw Exceptions.badRequest("Role is not registered: " + roleEnum.name());
        }

        String targetTenantId;
        if (Role.SUPER_ADMIN.name().equals(currentRole)) {
            targetTenantId = normalizeTenantCode(request.getTenantId());
            if (targetTenantId == null || targetTenantId.isBlank()) {
                throw Exceptions.badRequest("tenantId is required for SUPER_ADMIN");
            }
            assertNotReservedTenant(targetTenantId);
        } else if (Role.TENANT_ADMIN.name().equals(currentRole)) {
            if (roleEnum != Role.USER) {
                throw Exceptions.forbidden("TENANT_ADMIN can only create USER (student) accounts");
            }
            targetTenantId = TenantContext.getTenantId();
        } else {
            throw Exceptions.forbidden("Insufficient permissions to create users");
        }

        if (!tenantRepository.existsByTenantCode(targetTenantId)) {
            throw Exceptions.notFound("Tenant not found");
        }

        Tenant targetTenant = tenantRepository.findByTenantCode(targetTenantId)
                .orElseThrow(() -> Exceptions.notFound("Tenant not found"));
        if (!"ACTIVE".equalsIgnoreCase(targetTenant.getStatus())
                && !Role.SUPER_ADMIN.name().equals(currentRole)) {
            throw Exceptions.forbidden("Cannot create users for a tenant that is not active");
        }

        UserAccount user = persistUser(
                targetTenantId, request.getUsername(), request.getPassword(), request.getName(), roleEnum, true);
        publishAudit("USER_CREATED", AuditEvent.CATEGORY_USER, targetTenantId,
                actorUsername(), actorRole(),
                "User created: " + user.getUsername() + " (" + user.getRole() + ")", user.getId());
        return toUserResponse(user);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> listUsers() {
        String role = TenantContext.getRole();
        if (Role.SUPER_ADMIN.name().equals(role)) {
            return userAccountRepository.findAll().stream().map(this::toUserResponse).toList();
        }
        if (Role.TENANT_ADMIN.name().equals(role)) {
            return userAccountRepository.findByTenantId(TenantContext.getTenantId()).stream()
                    .map(this::toUserResponse).toList();
        }
        throw Exceptions.forbidden("Insufficient permissions");
    }

    @Transactional
    public void changeOwnPassword(ChangePasswordRequest request) {
        Long userId = TenantContext.getUserId();
        if (userId == null) {
            throw Exceptions.unauthorized("Authentication required");
        }
        UserAccount user = userAccountRepository.findById(userId)
                .orElseThrow(() -> Exceptions.notFound("User not found"));
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw Exceptions.unauthorized("Current password is incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userAccountRepository.save(user);
        publishAudit("PASSWORD_CHANGED", AuditEvent.CATEGORY_AUTH, user.getTenantId(),
                actorUsername(), actorRole(),
                "Password changed by " + user.getUsername(), user.getId());
        log.info("Password changed by userId={}", userId);
    }

    @Transactional
    public UserResponse resetPassword(Long userId, ResetPasswordRequest request) {
        String currentRole = TenantContext.getRole();
        if (currentRole == null) {
            throw Exceptions.unauthorized("Authentication required");
        }
        UserAccount target = userAccountRepository.findById(userId)
                .orElseThrow(() -> Exceptions.notFound("User not found"));

        if (Role.SUPER_ADMIN.name().equals(target.getRole())) {
            throw Exceptions.forbidden("Super admin password cannot be reset by another account");
        }

        if (Role.SUPER_ADMIN.name().equals(currentRole)) {
            // platform admin may reset tenant admins and campus users
        } else if (Role.TENANT_ADMIN.name().equals(currentRole)) {
            if (!target.getTenantId().equals(TenantContext.getTenantId())) {
                throw Exceptions.forbidden("Cannot reset a password outside your tenant");
            }
            if (!Role.USER.name().equals(target.getRole())) {
                throw Exceptions.forbidden("Tenant admin can only reset student / user passwords");
            }
        } else {
            throw Exceptions.forbidden("Insufficient permissions to reset passwords");
        }

        target.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userAccountRepository.save(target);
        publishAudit("PASSWORD_RESET", AuditEvent.CATEGORY_AUTH, target.getTenantId(),
                actorUsername(), actorRole(),
                "Password reset for " + target.getUsername(), target.getId());
        log.info("Password reset for userId={} by role={}", userId, currentRole);
        return toUserResponse(target);
    }

    @Transactional
    public UserResponse updateUser(Long userId, UpdateUserRequest request) {
        String currentRole = TenantContext.getRole();
        if (currentRole == null) {
            throw Exceptions.unauthorized("Authentication required");
        }
        UserAccount target = userAccountRepository.findById(userId)
                .orElseThrow(() -> Exceptions.notFound("User not found"));

        if (Role.SUPER_ADMIN.name().equals(target.getRole())) {
            throw Exceptions.forbidden("SUPER_ADMIN account cannot be updated through this API");
        }

        Role roleEnum;
        try {
            roleEnum = Role.valueOf(request.getRole());
        } catch (IllegalArgumentException ex) {
            throw Exceptions.badRequest("Invalid role");
        }
        if (roleEnum == Role.SUPER_ADMIN) {
            throw Exceptions.forbidden("Cannot assign SUPER_ADMIN role");
        }
        if (roleRepository.findByName(roleEnum.name()).isEmpty()) {
            throw Exceptions.badRequest("Role is not registered: " + roleEnum.name());
        }

        if (Role.SUPER_ADMIN.name().equals(currentRole)) {
            if (notBlank(request.getTenantId())) {
                String newTenant = normalizeTenantCode(request.getTenantId());
                assertNotReservedTenant(newTenant);
                if (!tenantRepository.existsByTenantCode(newTenant)) {
                    throw Exceptions.notFound("Tenant not found");
                }
                target.setTenantId(newTenant);
            }
        } else if (Role.TENANT_ADMIN.name().equals(currentRole)) {
            if (!target.getTenantId().equals(TenantContext.getTenantId())) {
                throw Exceptions.forbidden("Cannot update a user outside your tenant");
            }
            if (roleEnum != Role.USER) {
                throw Exceptions.forbidden("TENANT_ADMIN can only manage USER accounts");
            }
            if (!Role.USER.name().equals(target.getRole())) {
                throw Exceptions.forbidden("TENANT_ADMIN can only update USER accounts");
            }
        } else {
            throw Exceptions.forbidden("Insufficient permissions to update users");
        }

        target.setName(request.getName());
        target.setRole(roleEnum.name());
        if (request.getActive() != null) {
            target.setActive(request.getActive());
            if (!request.getActive()) {
                refreshTokenRepository.deleteByUserId(target.getId());
            }
        }
        UserAccount saved = userAccountRepository.save(target);
        publishAudit("USER_UPDATED", AuditEvent.CATEGORY_USER, saved.getTenantId(),
                actorUsername(), actorRole(),
                "User updated: " + saved.getUsername(), saved.getId());
        return toUserResponse(saved);
    }

    @Transactional
    public void deleteUser(Long userId) {
        String currentRole = TenantContext.getRole();
        if (currentRole == null) {
            throw Exceptions.unauthorized("Authentication required");
        }
        UserAccount target = userAccountRepository.findById(userId)
                .orElseThrow(() -> Exceptions.notFound("User not found"));

        if (Role.SUPER_ADMIN.name().equals(target.getRole())) {
            throw Exceptions.forbidden("SUPER_ADMIN account cannot be deleted");
        }
        if (TenantContext.getUserId() != null && TenantContext.getUserId().equals(target.getId())) {
            throw Exceptions.badRequest("You cannot delete your own account");
        }

        if (Role.SUPER_ADMIN.name().equals(currentRole)) {
            // ok
        } else if (Role.TENANT_ADMIN.name().equals(currentRole)) {
            if (!target.getTenantId().equals(TenantContext.getTenantId())) {
                throw Exceptions.forbidden("Cannot delete a user outside your tenant");
            }
            if (!Role.USER.name().equals(target.getRole())) {
                throw Exceptions.forbidden("TENANT_ADMIN can only delete USER accounts");
            }
        } else {
            throw Exceptions.forbidden("Insufficient permissions to delete users");
        }

        String tenantId = target.getTenantId();
        String username = target.getUsername();
        Long deletedId = target.getId();
        refreshTokenRepository.deleteByUserId(target.getId());
        userAccountRepository.delete(target);
        publishAudit("USER_DELETED", AuditEvent.CATEGORY_USER, tenantId,
                actorUsername(), actorRole(),
                "User deleted: " + username, deletedId);
        log.info("Deleted userId={} by role={}", userId, currentRole);
    }

    @Transactional
    public UserResponse verifyUser(Long userId) {
        UserAccount target = requireManageableStudent(userId);
        target.setActive(true);
        UserAccount saved = userAccountRepository.save(target);
        publishAudit("STUDENT_VERIFIED", AuditEvent.CATEGORY_USER, saved.getTenantId(),
                actorUsername(), actorRole(),
                "Student verified: " + saved.getUsername(), saved.getId());
        log.info("Student verified userId={} tenant={} by={}", userId, saved.getTenantId(), TenantContext.getRole());
        return toUserResponse(saved);
    }

    @Transactional
    public UserResponse rejectUser(Long userId) {
        UserAccount target = requireManageableStudent(userId);
        target.setActive(false);
        refreshTokenRepository.deleteByUserId(target.getId());
        UserAccount saved = userAccountRepository.save(target);
        publishAudit("STUDENT_REJECTED", AuditEvent.CATEGORY_USER, saved.getTenantId(),
                actorUsername(), actorRole(),
                "Student rejected/deactivated: " + saved.getUsername(), saved.getId());
        log.info("Student rejected/deactivated userId={} tenant={} by={}",
                userId, saved.getTenantId(), TenantContext.getRole());
        return toUserResponse(saved);
    }

    private UserAccount requireManageableStudent(Long userId) {
        String currentRole = TenantContext.getRole();
        if (currentRole == null) {
            throw Exceptions.unauthorized("Authentication required");
        }
        UserAccount target = userAccountRepository.findById(userId)
                .orElseThrow(() -> Exceptions.notFound("User not found"));

        if (!Role.USER.name().equals(target.getRole())) {
            throw Exceptions.forbidden("Only student (USER) accounts can be verified this way");
        }

        if (Role.SUPER_ADMIN.name().equals(currentRole)) {
            return target;
        }
        if (Role.TENANT_ADMIN.name().equals(currentRole)) {
            if (!target.getTenantId().equals(TenantContext.getTenantId())) {
                throw Exceptions.forbidden("You can only verify students in your own college");
            }
            return target;
        }
        throw Exceptions.forbidden("Insufficient permissions to verify students");
    }

    private Tenant persistNewTenant(String tenantCode, String tenantName, String email, String status) {
        if (tenantRepository.existsByTenantCode(tenantCode)) {
            throw Exceptions.conflict("Tenant code already exists");
        }
        Tenant tenant = tenantRepository.save(Tenant.builder()
                .tenantCode(tenantCode)
                .tenantName(tenantName)
                .email(email)
                .status(status)
                .build());
        tenantEventPublisher.publish(TenantEvent.of(
                TenantEvent.CREATED, tenant.getTenantCode(), tenant.getTenantCode(), tenant.getStatus()));
        return tenant;
    }

    private UserAccount persistUser(
            String tenantId, String username, String rawPassword, String name, Role role, boolean active) {
        if (userAccountRepository.existsByUsername(username)) {
            throw Exceptions.conflict("Username already exists");
        }
        if (roleRepository.findByName(role.name()).isEmpty()) {
            throw Exceptions.badRequest("Role is not registered: " + role.name());
        }
        return userAccountRepository.save(UserAccount.builder()
                .tenantId(tenantId)
                .username(username)
                .passwordHash(passwordEncoder.encode(rawPassword))
                .name(name)
                .role(role.name())
                .active(active)
                .build());
    }

    private static String normalizeTenantCode(String tenantCode) {
        return tenantCode == null ? null : tenantCode.trim().toUpperCase();
    }

    private static void assertNotReservedTenant(String tenantCode) {
        if ("PLATFORM".equalsIgnoreCase(tenantCode)) {
            throw Exceptions.badRequest("Tenant code PLATFORM is reserved for the platform super admin");
        }
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private void publishAudit(
            String action,
            String category,
            String tenantId,
            String actorUsername,
            String actorRole,
            String summary,
            Long entityId) {
        AuditEvent event = AuditEvent.of(action, category, tenantId, actorUsername, actorRole, summary, entityId);
        afterCommit(() -> auditEventPublisher.publish(event));
    }

    private void afterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }

    private static String actorUsername() {
        String username = TenantContext.getUsername();
        return username == null || username.isBlank() ? "system" : username;
    }

    private static String actorRole() {
        String role = TenantContext.getRole();
        return role == null || role.isBlank() ? "SYSTEM" : role;
    }

    private void requireRole(Role role) {
        if (!role.name().equals(TenantContext.getRole())) {
            throw Exceptions.forbidden("Only " + role.name() + " can perform this action");
        }
    }

    private TenantResponse toTenantResponse(Tenant tenant) {
        return TenantResponse.builder()
                .id(tenant.getId())
                .tenantCode(tenant.getTenantCode())
                .tenantName(tenant.getTenantName())
                .email(tenant.getEmail())
                .status(tenant.getStatus())
                .createdAt(tenant.getCreatedAt())
                .updatedAt(tenant.getUpdatedAt())
                .build();
    }

    private UserResponse toUserResponse(UserAccount user) {
        return UserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .name(user.getName())
                .role(user.getRole())
                .tenantId(user.getTenantId())
                .active(user.isActive())
                .build();
    }
}
