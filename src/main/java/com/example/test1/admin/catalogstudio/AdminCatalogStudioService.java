package com.example.test1.admin.catalogstudio;

import com.example.test1.admin.access.AdminAccessService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Pattern;

@Service
public class AdminCatalogStudioService {
    private static final long LIMIT_BYTES=42L*1024*1024;
    private static final int LIMIT_ROWS=20000;
    private static final Pattern FIELD_KEY=Pattern.compile("^[a-z][a-z0-9_]{1,63}$");
    private static final Set<String> RESERVED=Set.of("id","source_key","name_ar","name_en","name",
            "active_ingredient","strength","dosage_form","packaging","manufacturer","status",
            "review_status","commission_category_code","custom_json","source_name","created_at","updated_at");
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final AdminAccessService access;
    private final AdminCatalogPublishService publisher;
    public AdminCatalogStudioService(JdbcTemplate jdbc,ObjectMapper mapper,AdminAccessService access,AdminCatalogPublishService publisher){
        this.jdbc=jdbc;this.mapper=mapper;this.access=access;this.publisher=publisher;
    }
    public record Column(String key,String titleAr,String titleEn,String type,boolean visible,int sortOrder) {}
    public record Entry(String id,String sourceKey,String nameAr,String nameEn,String activeIngredient,
                        String strength,String dosageForm,String packaging,String manufacturer,
                        String commissionCategoryCode,Map<String,Object> custom,String sourceName,
                        String status,String updatedAt) {}
    public record Page(List<Entry> items,int page,int size,long totalElements,int totalPages) {}
    public record Stats(long total,long draft,long review,long published) {}
    public record ImportPreview(int totalRows,int validRows,int invalidRows,int duplicateInFile,
                                List<Map<String,String>> sample,List<String> errors,List<String> columns) {}
    public record ImportDone(int created,int duplicatesSkipped,int totalRows) {}

    private ResponseStatusException invalid(String msg){
        return new ResponseStatusException(HttpStatus.BAD_REQUEST,msg);
    }
    private String safe(String s,int max,String field){
        String v=s==null?"":s.trim();
        if(v.length()>max)throw invalid(field+" too long (max "+max+")");
        return v;
    }
    private void audit(Authentication a,String action,String id,String description) {
        jdbc.update("insert into dawakom_catalog_audit(actor_email,action_name,item_id,description) values(?,?,?,?)",
                a.getName(),action,id,description.length()>255?description.substring(0,255):description);
    }
    private Map<String,Object> decodeCustom(String raw) {
        try {
            JsonNode node=mapper.readTree(raw);
            Map<String,Object> out=new LinkedHashMap<>();
            if(node!=null && node.isObject()) {
                var it=node.properties().iterator();
                while(it.hasNext()) {
                    var e=it.next();
                    if(out.size()>=100)break;
                    out.put(e.getKey(),e.getValue().isNull()?"":e.getValue().asString(""));
                }
            }
            return out;
        }catch(Exception e){return Map.of();}
    }
    private String encodeCustom(Map<String,Object> custom){
        if(custom==null)return "{}";
        if(custom.size()>100)throw invalid("Too many custom fields");
        Map<String,Column> definitions=new HashMap<>();
        for(Column c:columns())definitions.put(c.key(),c);
        Map<String,String> clean=new LinkedHashMap<>();
        custom.forEach((key,val)->{
            Column definition=definitions.get(key);
            if(definition==null)throw invalid("Unknown custom field: "+key);
            String value=safe(val==null?"":val.toString(),600,key);
            if(!value.isBlank()) {
                try {
                    switch(definition.type()) {
                        case "NUMBER" -> new BigDecimal(value);
                        case "DATE" -> LocalDate.parse(value);
                        case "BOOLEAN" -> {
                            if(!Set.of("true","false").contains(value.toLowerCase(Locale.ROOT)))
                                throw new IllegalArgumentException("Invalid boolean");
                        }
                        default -> { }
                    }
                } catch(Exception e){throw invalid("Invalid "+definition.type()+" for "+key);}
            }
            clean.put(key,value);
        });
        try{return mapper.writeValueAsString(clean);}
        catch(Exception e){throw invalid("Invalid custom data");}
    }
    public List<Column> columns(){
        return jdbc.query("select field_key,title_ar,title_en,field_type,visible,sort_order from dawakom_catalog_columns order by sort_order,field_key",
                (rs,i)->new Column(rs.getString(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getBoolean(5),rs.getInt(6)));
    }
    @Transactional
    public Column upsertColumn(Authentication a,Column c){
        access.require(a,"CATALOG_EDIT");
        if(c==null || c.key()==null || !FIELD_KEY.matcher(c.key()).matches() || RESERVED.contains(c.key()))
            throw invalid("Invalid or reserved field key");
        String type=c.type()==null?"TEXT":c.type().toUpperCase(Locale.ROOT);
        if(!Set.of("TEXT","NUMBER","DATE","BOOLEAN").contains(type))throw invalid("Unsupported field type");
        String ar=safe(c.titleAr(),100,"titleAr"),en=safe(c.titleEn(),100,"titleEn");
        if(ar.isBlank() || en.isBlank())throw invalid("Arabic and English column titles required");
        if(c.sortOrder()<0 || c.sortOrder()>10000)throw invalid("Invalid sort order");
        jdbc.update("insert into dawakom_catalog_columns(field_key,title_ar,title_en,field_type,visible,sort_order) values(?,?,?,?,?,?) on duplicate key update title_ar=values(title_ar),title_en=values(title_en),visible=values(visible),sort_order=values(sort_order)",
                c.key(),ar,en,type,c.visible(),c.sortOrder());
        audit(a,"COLUMN",null,c.key());
        return columns().stream().filter(x->x.key().equals(c.key())).findFirst().orElseThrow();
    }
    public Stats stats(){
        var rows=jdbc.queryForList("select review_status,count(*) n from dawakom_catalog_entries group by review_status");
        long draft=0,review=0,published=0;
        for(var r:rows){long n=((Number)r.get("n")).longValue();String s=(String)r.get("review_status");
            switch(s){case "DRAFT" -> draft+=n;case "REVIEW" -> review+=n;case "PUBLISHED" -> published+=n;}}
        return new Stats(draft+review+published,draft,review,published);
    }
    private Entry row(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Entry(rs.getString("id"),rs.getString("source_key"),rs.getString("name_ar"),
                rs.getString("name_en"),rs.getString("active_ingredient"),rs.getString("strength"),
                rs.getString("dosage_form"),rs.getString("packaging"),rs.getString("manufacturer"),
                rs.getString("commission_category_code"),decodeCustom(rs.getString("custom_json")),
                rs.getString("source_name"),rs.getString("review_status"),
                rs.getTimestamp("updated_at").toInstant().toString());
    }
    public Page list(String q,String status,int page,int size){
        if(page<0 || size<1 || size>100 || (q!=null && q.length()>160))throw invalid("Invalid pagination/search");
        String s=status==null?"ALL":status.toUpperCase(Locale.ROOT);
        if(!Set.of("ALL","DRAFT","REVIEW","PUBLISHED").contains(s))throw invalid("Invalid status");
        String pattern="%"+(q==null?"":q.trim().toLowerCase(Locale.ROOT))+"%";
        String where=" where (?='ALL' or review_status=?) and (lower(name_ar) like ? or lower(name_en) like ? or lower(manufacturer) like ? or lower(active_ingredient) like ? or lower(source_key) like ?)";
        Long total=jdbc.queryForObject("select count(*) from dawakom_catalog_entries"+where,Long.class,s,s,pattern,pattern,pattern,pattern,pattern);
        var items=jdbc.query("select * from dawakom_catalog_entries"+where+" order by updated_at desc,id limit ? offset ?",
                (rs,i)->row(rs),s,s,pattern,pattern,pattern,pattern,pattern,size,page*size);
        long n=total==null?0:total;
        return new Page(items,page,size,n,(int)((n+size-1)/size));
    }
    public Entry get(String id){
        List<Entry> values=jdbc.query("select * from dawakom_catalog_entries where id=?",(rs,i)->row(rs),id);
        if(values.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Catalog entry not found");
        return values.get(0);
    }
    @Transactional
    public Entry save(Authentication a,String id,Map<String,Object> values){
        access.require(a,"CATALOG_EDIT");
        if(values==null)throw invalid("Missing item");
        String ar=safe(Objects.toString(values.get("nameAr"),""),255,"nameAr");
        String en=safe(Objects.toString(values.get("nameEn"),""),255,"nameEn");
        if(ar.isBlank() && en.isBlank())throw invalid("At least one name is required");
        String status=safe(Objects.toString(values.getOrDefault("status","DRAFT")),24,"status").toUpperCase(Locale.ROOT);
        if(!Set.of("DRAFT","REVIEW","PUBLISHED").contains(status))throw invalid("Invalid status");
        if("PUBLISHED".equals(status) && en.isBlank())
            throw invalid("English name is required for publication");
        String ingredient=safe(Objects.toString(values.getOrDefault("activeIngredient","")),1000,"ingredient");
        String strength=safe(Objects.toString(values.getOrDefault("strength","")),255,"strength");
        String form=safe(Objects.toString(values.getOrDefault("dosageForm","")),255,"dosageForm");
        String pack=safe(Objects.toString(values.getOrDefault("packaging","")),500,"packaging");
        String maker=safe(Objects.toString(values.getOrDefault("manufacturer","")),255,"manufacturer");
        String category=safe(Objects.toString(values.getOrDefault("commissionCategoryCode","")),80,"commissionCategoryCode");
        @SuppressWarnings("unchecked") Map<String,Object> custom=values.get("custom") instanceof Map<?,?> m?
                (Map<String,Object>)m:Map.of();
        String json=encodeCustom(custom);
        String source=safe(Objects.toString(values.getOrDefault("sourceName","manual")),100,"sourceName");
        if(id==null){
            id=UUID.randomUUID().toString();
            String sourceKey="manual:"+id;
            jdbc.update("insert into dawakom_catalog_entries(id,source_key,name_ar,name_en,active_ingredient,strength,dosage_form,packaging,manufacturer,commission_category_code,custom_json,source_name,review_status) values(?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    id,sourceKey,ar,en,ingredient,strength,form,pack,maker,category,json,source,status);
            audit(a,"CREATE",id,sourceKey);
        } else {
            try{UUID.fromString(id);}catch(Exception e){throw invalid("Invalid entry id");}
            int count=jdbc.update("update dawakom_catalog_entries set name_ar=?,name_en=?,active_ingredient=?,strength=?,dosage_form=?,packaging=?,manufacturer=?,commission_category_code=?,custom_json=?,review_status=? where id=?",
                    ar,en,ingredient,strength,form,pack,maker,category,json,status,id);
            if(count==0)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Entry not found");
            audit(a,"UPDATE",id,status);
        }
        publisher.syncEditedEntry(id);
        return get(id);
    }

    private record ParsedRow(String sourceKey,Map<String,Object> values) {}
    private record ParsedFile(List<ParsedRow> valid,int total,int invalid,int duplicates,
                              List<String> errors,List<Map<String,String>> sample,List<String> inputColumns) {}
    private String field(Map<String,String> m,String...names){
        for(String name:names){String v=m.get(name);if(v!=null && !v.isBlank())return v.trim();}return "";
    }
    private String cleanKey(String key){return key.trim().toLowerCase(Locale.ROOT).replace('-', '_');}
    private String toScalar(JsonNode n){return n==null || n.isNull() || n.isObject() || n.isArray()?"":n.asString("");}
    private Map<String,String> jsonMap(JsonNode n){
        if(!n.isObject())throw invalid("Each row must be a JSON object");
        Map<String,String> m=new LinkedHashMap<>();
        for(var e:n.properties()) m.put(cleanKey(e.getKey()),toScalar(e.getValue()));
        return m;
    }
    private List<List<String>> parseCsv(String csv){
        List<List<String>> rows=new ArrayList<>();List<String> row=new ArrayList<>();
        StringBuilder part=new StringBuilder();boolean quote=false;
        for(int i=0;i<csv.length();i++){
            char c=csv.charAt(i);
            if(c=='"') {if(quote && i+1<csv.length() && csv.charAt(i+1)=='"'){part.append('"');i++;}
                else quote=!quote;}
            else if(c==',' && !quote){row.add(part.toString());part.setLength(0);}
            else if((c=='\n'||c=='\r') && !quote){
                if(c=='\r' && i+1<csv.length() && csv.charAt(i+1)=='\n')i++;
                row.add(part.toString());part.setLength(0);
                if(row.stream().anyMatch(s->!s.isBlank()))rows.add(row);
                row=new ArrayList<>();if(rows.size()>LIMIT_ROWS+1)throw invalid("Too many rows");
            }else part.append(c);
        }
        if(quote)throw invalid("Unclosed CSV quote");
        row.add(part.toString());if(row.stream().anyMatch(s->!s.isBlank()))rows.add(row);
        return rows;
    }
    private ParsedFile parse(MultipartFile file){
        if(file==null || file.isEmpty() || file.getSize()>LIMIT_BYTES)throw invalid("File must be between 1B and 42MB");
        String filename=Objects.toString(file.getOriginalFilename(),"").toLowerCase(Locale.ROOT);
        try {
            byte[] data=file.getBytes();List<Map<String,String>> rows=new ArrayList<>();
            List<String> headers=new ArrayList<>();
            if(filename.endsWith(".json")){
                JsonNode root=mapper.readTree(data);
                JsonNode records=root.isArray()?root:root.path("records");
                if(!records.isArray()) records=root.path("items");
                if(!records.isArray())records=root.path("products");
                if(!records.isArray())throw invalid("JSON must be an array or contain records/items/products");
                if(records.size()>LIMIT_ROWS)throw invalid("Max 20000 rows");
                for(JsonNode row:records){Map<String,String> m=jsonMap(row);rows.add(m);headers.addAll(m.keySet());}
            }else if(filename.endsWith(".csv")){
                String decoded=new String(data,StandardCharsets.UTF_8).replaceFirst("^\\uFEFF","");
                var all=parseCsv(decoded);
                if(all.isEmpty())throw invalid("Empty CSV");
                headers=all.get(0).stream().map(this::cleanKey).toList();
                if(new HashSet<>(headers).size()!=headers.size())throw invalid("Duplicate CSV column");
                for(int n=1;n<all.size();n++){
                    var line=all.get(n);if(line.size()!=headers.size())throw invalid("CSV line "+(n+1)+" has invalid column count");
                    Map<String,String> m=new LinkedHashMap<>();for(int i=0;i<headers.size();i++)m.put(headers.get(i),line.get(i));rows.add(m);
                }
            }else throw invalid("Only JSON or UTF-8 CSV supported");
            if(rows.isEmpty())throw invalid("No records");
            Set<String> known=new HashSet<>();for(Column c:columns())known.add(c.key());
            List<ParsedRow> valid=new ArrayList<>();List<String> errs=new ArrayList<>();
            List<Map<String,String>> sample=new ArrayList<>();Set<String> seen=new HashSet<>();int bad=0,dups=0;
            int index=0;
            for(Map<String,String> m:rows){index++;
                try{
                    String nameAr=safe(field(m,"name_ar","namear","arabic_name"),255,"name_ar");
                    String nameEn=safe(field(m,"name_en","nameen","english_name","name"),255,"name_en");
                    if(nameAr.isBlank() && nameEn.isBlank())throw invalid("Name missing");
                    String src=safe(field(m,"record_id","source_key","source_product_id"),160,"source id");
                    if(src.isBlank())src="import:"+UUID.nameUUIDFromBytes((nameAr+"|"+nameEn+"|"+field(m,"company_as_published","manufacturer","company")+"|"+field(m,"strength","strength_as_published")).getBytes(StandardCharsets.UTF_8));
                    if(field(m,"source_product_id").matches("[0-9]{1,16}") && !src.startsWith("SY-MOH-"))src="SY-MOH-"+field(m,"source_product_id");
                    if(!seen.add(src)){dups++;continue;}
                    Map<String,String> custom=new LinkedHashMap<>();for(String key:known)if(m.containsKey(key))custom.put(key,safe(m.get(key),600,key));
                    Map<String,Object> value=new LinkedHashMap<>();
                    value.put("nameAr",nameAr);value.put("nameEn",nameEn);
                    value.put("activeIngredient",safe(field(m,"active_ingredient","ingredient_as_published","ingredient"),1000,"ingredient"));
                    value.put("strength",safe(field(m,"strength","strength_as_published"),255,"strength"));
                    value.put("dosageForm",safe(field(m,"dosage_form","form_as_published","form"),255,"form"));
                    value.put("packaging",safe(field(m,"packaging","pack_as_published","pack"),500,"pack"));
                    value.put("manufacturer",safe(field(m,"manufacturer","company_as_published","company"),255,"manufacturer"));
                    value.put("commissionCategoryCode",safe(field(m,"commission_category_code"),80,"commission category"));
                    value.put("custom",custom);
                    valid.add(new ParsedRow(src,value));
                    if(sample.size()<8)sample.add(Map.of("sourceKey",src,"nameAr",nameAr,"nameEn",nameEn,
                            "manufacturer",value.get("manufacturer").toString()));
                }catch(Exception ex){bad++;if(errs.size()<12)errs.add("Row "+index+": "+ex.getMessage());}
            }
            return new ParsedFile(valid,rows.size(),bad,dups,errs,sample,new TreeSet<>(headers).stream().toList());
        }catch(ResponseStatusException e){throw e;}
        catch(Exception e){throw invalid("Cannot read file: "+e.getMessage());}
    }
    public ImportPreview preview(MultipartFile f){
        var p=parse(f);
        return new ImportPreview(p.total(),p.valid().size(),p.invalid(),p.duplicates(),p.sample(),p.errors(),p.inputColumns());
    }
    @Transactional
    public ImportDone commit(Authentication a,MultipartFile f){
        access.require(a,"CATALOG_IMPORT");
        var p=parse(f);
        if(p.invalid()>0)throw invalid("Fix invalid rows before import: "+p.errors().get(0));
        int created=0, skipped=0;
        String sourceName=safe(Objects.toString(f.getOriginalFilename(),"import"),100,"filename");
        for(var row:p.valid()){
            var v=row.values();
            String custom=encodeCustom(castMap(v.get("custom")));
            int changed=jdbc.update("insert ignore into dawakom_catalog_entries(id,source_key,name_ar,name_en,active_ingredient,strength,dosage_form,packaging,manufacturer,commission_category_code,custom_json,source_name,review_status) values(?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    UUID.randomUUID().toString(),row.sourceKey(),v.get("nameAr"),v.get("nameEn"),v.get("activeIngredient"),v.get("strength"),v.get("dosageForm"),v.get("packaging"),v.get("manufacturer"),v.get("commissionCategoryCode"),custom,sourceName,"REVIEW");
            if(changed>0)created++;else skipped++;
        }
        audit(a,"IMPORT",null,"File: "+sourceName+"; created="+created+"; duplicates="+skipped);
        return new ImportDone(created,skipped+p.duplicates(),p.total());
    }
    @SuppressWarnings("unchecked") private Map<String,Object> castMap(Object o){
        return o instanceof Map<?,?> map ? (Map<String,Object>)map : Map.of();
    }
}
