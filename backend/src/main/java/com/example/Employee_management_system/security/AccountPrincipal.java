package com.example.Employee_management_system.security;

import com.example.Employee_management_system.entity.Account;
import com.example.Employee_management_system.entity.Role;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/** Thông tin tài khoản tại thời điểm đăng nhập, được giữ trong session. */
@Getter
public class AccountPrincipal implements UserDetails {

    private final Long id;
    private final String username;
    private final String password;
    private final Role role;
    private final boolean enabled;

    public AccountPrincipal(Account account) {
        this.id = account.getId();
        this.username = account.getUsername();
        this.password = account.getPasswordHash();
        this.role = account.getRole();
        this.enabled = account.isEnabled();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    boolean matches(Account account) {
        return account.isEnabled()
                && account.getRole() == role
                && account.getPasswordHash().equals(password);
    }
}
