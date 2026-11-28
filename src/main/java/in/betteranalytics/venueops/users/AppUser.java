package in.betteranalytics.venueops.users;

import in.betteranalytics.venueops.common.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "app_users")
public class AppUser extends TenantScopedEntity {
    @Column(name = "external_uid")
    private String externalUid;
    @Column(nullable = false)
    private String email;
    @Column(nullable = false)
    private String name;
    private String phone;
    @Column(nullable = false)
    private String role;
    @Column(nullable = false)
    private boolean active = true;

    protected AppUser() {}

    public AppUser(String email, String name, String phone, String role) {
        this.email = email.toLowerCase();
        this.name = name;
        this.phone = phone;
        this.role = role;
    }

    public String getExternalUid() { return externalUid; }
    public void setExternalUid(String externalUid) { this.externalUid = externalUid; }
    public String getEmail() { return email; }
    public String getName() { return name; }
    public String getPhone() { return phone; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
