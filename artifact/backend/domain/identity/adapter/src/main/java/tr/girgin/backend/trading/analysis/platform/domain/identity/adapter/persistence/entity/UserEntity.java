package tr.girgin.backend.trading.analysis.platform.domain.identity.adapter.persistence.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import tr.girgin.backend.trading.analysis.platform.domain.identity.adapter.persistence.IdentityPersistenceConfiguration;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.PasswordHash;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.RoleId;
import tr.girgin.backend.trading.analysis.platform.domain.identity.core.model.Username;

@Entity
@Table(name = "USERS", schema = IdentityPersistenceConfiguration.SCHEMA)
@EntityListeners(AuditingEntityListener.class)
public class UserEntity {

    @EmbeddedId
    private UserIdEmbeddable id;

    @Convert(converter = UsernameAttributeConverter.class)
    @Column(name = "USERNAME")
    private Username username;

    @Convert(converter = PasswordHashAttributeConverter.class)
    @Column(name = "PASSWORD_HASH")
    private PasswordHash passwordHash;

    @Column(name = "ENABLED")
    private boolean enabled;

    @Column(name = "MUST_CHANGE_PASSWORD")
    private boolean mustChangePassword;

    @Column(name = "FAILED_LOGIN_COUNT")
    private int failedLoginCount;

    @Column(name = "LOCKED_UNTIL")
    private Instant lockedUntil;

    @Column(name = "LAST_LOGIN_AT")
    private Instant lastLoginAt;

    @CreatedDate
    @Column(name = "CREATED_AT", updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "UPDATED_AT")
    private Instant updatedAt;

    @Embedded
    private AnalysisLimitsEmbeddable analysisLimits;

    @Version
    @Column(name = "VERSION")
    private Long version;

    @ElementCollection
    @CollectionTable(
            name = "USER_ROLES",
            schema = IdentityPersistenceConfiguration.SCHEMA,
            joinColumns = @JoinColumn(name = "USER_ID"))
    @Column(name = "ROLE_ID")
    @Convert(converter = RoleIdAttributeConverter.class)
    private Set<RoleId> roleIds = new HashSet<>();

    public UserEntity() {}

    public UserIdEmbeddable getId() {
        return id;
    }

    public void setId(UserIdEmbeddable id) {
        this.id = id;
    }

    public Username getUsername() {
        return username;
    }

    public void setUsername(Username username) {
        this.username = username;
    }

    public PasswordHash getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(PasswordHash passwordHash) {
        this.passwordHash = passwordHash;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isMustChangePassword() {
        return mustChangePassword;
    }

    public void setMustChangePassword(boolean mustChangePassword) {
        this.mustChangePassword = mustChangePassword;
    }

    public int getFailedLoginCount() {
        return failedLoginCount;
    }

    public void setFailedLoginCount(int failedLoginCount) {
        this.failedLoginCount = failedLoginCount;
    }

    public Instant getLockedUntil() {
        return lockedUntil;
    }

    public void setLockedUntil(Instant lockedUntil) {
        this.lockedUntil = lockedUntil;
    }

    public Instant getLastLoginAt() {
        return lastLoginAt;
    }

    public void setLastLoginAt(Instant lastLoginAt) {
        this.lastLoginAt = lastLoginAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public AnalysisLimitsEmbeddable getAnalysisLimits() {
        return analysisLimits;
    }

    public void setAnalysisLimits(AnalysisLimitsEmbeddable analysisLimits) {
        this.analysisLimits = analysisLimits;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }

    public Set<RoleId> getRoleIds() {
        return roleIds;
    }

    public void setRoleIds(Set<RoleId> roleIds) {
        this.roleIds = roleIds;
    }
}
