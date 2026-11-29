package com.example.test1.admin.access;

import com.example.test1.security.auth.Roles;
import com.example.test1.userAccount.UserAccount;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

interface AdminUserAccountRepository extends JpaRepository<UserAccount, UUID> {
    List<UserAccount> findByRoleOrderByEmailAsc(Roles role);
}

@Service
public class AdminAccessService {
    public static final Set<String> OPERATIONS = Set.of(
            "CATALOG_EDIT", "CATALOG_IMPORT", "SETTINGS_EDIT");
    private final JdbcTemplate jdbc;
    private final AdminUserAccountRepository users;
    @Value("${app.admin.owner-email:}") private String ownerEmail;

    public AdminAccessService(JdbcTemplate jdbc, AdminUserAccountRepository users) {
        this.jdbc=jdbc; this.users=users;
    }
    public boolean isOwner(Authentication a) {
        return a != null && a.isAuthenticated() && !ownerEmail.isBlank()
                && a.getName().equalsIgnoreCase(ownerEmail.trim());
    }
    public void requireOwner(Authentication a) {
        if (!isOwner(a)) throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Only configured owner admin can edit permissions");
    }
    public boolean allowed(Authentication a,String operation) {
        if (!OPERATIONS.contains(operation)) return false;
        if (isOwner(a)) return true;
        if (a == null || !a.isAuthenticated()) return false;
        Integer count=jdbc.queryForObject("select count(*) from dawakom_admin_grants where email=? and operation=?",
                Integer.class,a.getName().trim().toLowerCase(Locale.ROOT),operation);
        return count != null && count>0;
    }
    public void require(Authentication a,String operation) {
        if (!allowed(a,operation))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Permission denied: "+operation);
    }
    public record AdminUser(String email, String role, boolean owner, Set<String> grants) {}
    public record GrantsView(List<AdminUser> users,List<String> operations,boolean ownerSession) {}
    public GrantsView list(Authentication a) {
        var admins=users.findByRoleOrderByEmailAsc(Roles.ADMIN);
        var all=jdbc.query("select email,operation from dawakom_admin_grants",
                (rs,row)->new String[]{rs.getString(1),rs.getString(2)});
        Map<String,Set<String>> grants=new HashMap<>();
        for(var row:all) grants.computeIfAbsent(row[0],k->new HashSet<>()).add(row[1]);
        return new GrantsView(admins.stream().map(u->new AdminUser(u.getEmail(),"ADMIN",
                u.getEmail().equalsIgnoreCase(ownerEmail.trim()),
                grants.getOrDefault(u.getEmail().toLowerCase(Locale.ROOT),Set.of()))).toList(),
                OPERATIONS.stream().sorted().toList(),isOwner(a));
    }
    @Transactional
    public void change(Authentication actor,String email,String operation,boolean enabled) {
        requireOwner(actor);
        if (!OPERATIONS.contains(operation))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Unknown permission");
        if(email==null || email.length()>250)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid admin email");
        String normalized=email.trim().toLowerCase(Locale.ROOT);
        if (normalized.equals(ownerEmail.trim().toLowerCase(Locale.ROOT)))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Owner privileges cannot be changed");
        if (users.findByRoleOrderByEmailAsc(Roles.ADMIN).stream()
                .noneMatch(u->u.getEmail().equalsIgnoreCase(normalized)))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Admin not found");
        if(enabled) jdbc.update("insert into dawakom_admin_grants(email,operation,updated_by) values(?,?,?) on duplicate key update updated_by=values(updated_by), updated_at=current_timestamp",
                normalized,operation,actor.getName());
        else jdbc.update("delete from dawakom_admin_grants where email=? and operation=?", normalized,operation);
        jdbc.update("insert into dawakom_admin_access_audit(actor_email,target_email,operation,enabled) values(?,?,?,?)",
                actor.getName(),normalized,operation,enabled);
    }
}
