package com.example.test1.admin.settings;

import com.example.test1.admin.access.AdminAccessService;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@Service
public class AdminSettingsService {
    private static final Set<String> ALLOWED=Set.of(
        "support_email","support_whatsapp","announcement_ar","announcement_en");
    private final JdbcTemplate jdbc;
    private final AdminAccessService access;
    public AdminSettingsService(JdbcTemplate jdbc,AdminAccessService access){
        this.jdbc=jdbc;this.access=access;
    }
    public Map<String,String> read(){
        Map<String,String> all=new LinkedHashMap<>();
        for(String k:List.of("support_email","support_whatsapp","announcement_ar","announcement_en"))all.put(k,"");
        jdbc.query("select setting_key,setting_value from dawakom_app_setting",rs->{
            if(ALLOWED.contains(rs.getString(1)))all.put(rs.getString(1),rs.getString(2));
        });
        return all;
    }
    @Transactional
    public Map<String,String> save(Authentication actor,Map<String,String> body){
        access.require(actor,"SETTINGS_EDIT");
        if(body==null || body.keySet().stream().anyMatch(k->!ALLOWED.contains(k)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Unsupported settings key");
        for(var e:body.entrySet()){
            String value=e.getValue()==null?"":e.getValue().trim();
            if(value.length()>2000)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Value too long");
            jdbc.update("insert into dawakom_app_setting(setting_key,setting_value) values(?,?) on duplicate key update setting_value=values(setting_value)",e.getKey(),value);
            jdbc.update("insert into dawakom_app_settings_audit(actor_email,setting_key) values(?,?)",actor.getName(),e.getKey());
        }
        return read();
    }
}
