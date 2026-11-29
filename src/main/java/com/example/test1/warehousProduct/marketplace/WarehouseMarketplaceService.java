package com.example.test1.warehousProduct.marketplace;

import com.example.test1.categories.Category;
import com.example.test1.product.Product;
import com.example.test1.warehouse.Warehouse;
import com.example.test1.warehousProduct.WarehouseProduct;
import com.example.test1.warehousProduct.imports.WarehouseImportMatcher;
import com.example.test1.warehousProduct.imports.WarehouseImportParser;
import com.example.test1.warehousProduct.inventory.WarehouseInventoryRepository;
import jakarta.persistence.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Seller-owned product listings. The price/quantity live in WarehouseProduct.
 * Never mutate an existing shared catalog Product or historical OrderItem snapshot.
 */
@Service
public class WarehouseMarketplaceService {
    @PersistenceContext private EntityManager em;
    private final WarehouseInventoryRepository inventory;
    private final WarehouseImportParser parser;
    private final WarehouseImportMatcher numberParser;

    public WarehouseMarketplaceService(WarehouseInventoryRepository inventory,
            WarehouseImportParser parser, WarehouseImportMatcher numberParser) {
        this.inventory=inventory;this.parser=parser;this.numberParser=numberParser;
    }

    public record ItemRequest(String sku, String nameEn, String nameAr,
                              String strength, String dosageForm, String packaging,
                              UUID categoryId, BigDecimal price, Integer quantity) {}
    public record UpdateRequest(String nameEn, String nameAr, String strength,
                                String dosageForm, String packaging, BigDecimal price,
                                Integer quantity) {}
    public record ItemView(UUID listingId, UUID productId, String sku,
                           String nameEn, String nameAr, String strength,
                           String dosageForm, String packaging,
                           UUID categoryId, BigDecimal price, int quantity,
                           boolean active, boolean adminBlocked) {}
    public record MyPage(List<ItemView> items,int page,int size,long totalElements,int totalPages) {}
    public record PreviewRow(int line, String sku, String nameEn, String price,
                             String quantity, String error) {}
    public record ImportPreview(int total, int valid, int invalid, int duplicates,
                                List<PreviewRow> sample, List<String> errors) {}
    public record ImportResult(int created, int updated, int total, int rejected) {}

    private ResponseStatusException bad(String s){return new ResponseStatusException(HttpStatus.BAD_REQUEST,s);}
    private Warehouse wh(String email) {
        if(email==null || email.isBlank())throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return inventory.findWarehouseForEmail(email).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.FORBIDDEN,"Warehouse account required"));
    }
    private String val(String s, int max, String label) {
        String value=s==null?"":s.trim();
        if(value.length()>max)throw bad(label+" length must be <= "+max);
        return value;
    }
    private String sku(String s) {
        String x=val(s,90,"sku");
        if(!x.isBlank()&&!x.matches("[a-zA-Z0-9_.:/-]{1,90}"))
            throw bad("SKU may contain English letters, digits, - _ . : /");
        return x;
    }
    private String name(String s) {
        String x=val(s,255,"nameEn");
        if(x.isBlank())throw bad("English/Latin name is required");
        return x;
    }
    private BigDecimal price(BigDecimal p) {
        if(p==null || p.signum()<=0 || p.scale()>2 || p.precision()-p.scale()>13)
            throw bad("Price must be positive with up to two decimals");
        return p.setScale(2);
    }
    private int qty(Integer q) {
        if(q==null || q<0 || q>1_000_000)throw bad("Quantity must be 0..1000000");
        return q;
    }
    private Category category(UUID id) {
        if(id!=null){Category c=em.find(Category.class,id);
            if(c==null)throw bad("Unknown categoryId");return c;}
        List<Category> defaults=em.createQuery("select c from Category c where c.nameEn = :name",Category.class)
                .setParameter("name","Warehouse Unclassified").setMaxResults(1).getResultList();
        if(!defaults.isEmpty())return defaults.get(0);
        Category c=new Category(); c.setNameAr("أصناف المستودعات");
        c.setNameEn("Warehouse Unclassified");
        c.setImageUrl("/assets/category/uncategorized.png");c.setDate(Instant.now());
        em.persist(c);em.flush();return c;
    }
    private Warehouse lock(String email){
        UUID id=wh(email).getId();Warehouse w=inventory.lockWarehouse(id);
        if(w==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Warehouse missing");return w;
    }
    private WarehouseProduct sellerItem(UUID warehouseId,String sku) {
        return em.createQuery("""
                select wp from warehouse_product wp where wp.wareHouse.id=:wid
                  and wp.sellerManaged=true and wp.sellerSku=:sku
                """,WarehouseProduct.class)
                .setParameter("wid",warehouseId).setParameter("sku",sku)
                .setMaxResults(1).getResultStream().findFirst().orElse(null);
    }
    private ItemView view(WarehouseProduct wp){Product p=wp.getProduct();
        return new ItemView(wp.getId(),p.getId(),wp.getSellerSku(),
                p.getNameEn(),p.getNameAr(),p.getStrength(),p.getDosageForm(),
                p.getPackageDescription(),p.getCategory().getId(),wp.getPrice(),
                wp.getQuantity(),wp.isActive(),wp.isAdminBlocked());}

    private WarehouseProduct create(Warehouse w,String sellerSku,ItemRequest r,Category cat){
        Product p=new Product(); p.setNameEn(name(r.nameEn()));
        p.setNameAr(val(r.nameAr(),255,"nameAr"));
        p.setStrength(val(r.strength(),255,"strength"));
        p.setDosageForm(val(r.dosageForm(),255,"dosageForm"));
        p.setPackageDescription(val(r.packaging(),512,"packaging"));
        p.setCategory(cat);p.setActive(true);p.setCreatedAt(Instant.now());
        em.persist(p);
        WarehouseProduct wp=new WarehouseProduct();wp.setWareHouse(w);wp.setProduct(p);
        wp.setSellerManaged(true);wp.setSellerSku(sellerSku);
        wp.setPrice(price(r.price()));wp.setQuantity(qty(r.quantity()));
        wp.setActive(true);wp.setAdminBlocked(false);em.persist(wp);
        return wp;
    }
    @Transactional(readOnly=true)
    public MyPage mine(String email,String search,int page,int size){
        Warehouse w=wh(email);
        if(page<0 || size<1 || size>50 || (long)page*size>Integer.MAX_VALUE ||
                (search!=null && search.length()>120))throw bad("Invalid search/paging");
        String text=search==null?"":search.trim().toLowerCase(Locale.ROOT);
        text=text.replace("!","!!").replace("%","!%").replace("_","!_");
        String where=" where wp.wareHouse.id=:wid and wp.sellerManaged=true "
            +"and (lower(p.nameEn) like :q escape '!' or lower(p.nameAr) like :q escape '!')";
        long n=em.createQuery("select count(wp) from warehouse_product wp join wp.product p"+where,Long.class)
            .setParameter("wid",w.getId()).setParameter("q","%"+text+"%").getSingleResult();
        var items=em.createQuery("select wp from warehouse_product wp join fetch wp.product p"+where+
                    " order by p.nameEn asc,wp.id asc",WarehouseProduct.class)
            .setParameter("wid",w.getId()).setParameter("q","%"+text+"%")
            .setFirstResult(page*size).setMaxResults(size).getResultList();
        return new MyPage(items.stream().map(this::view).toList(),page,size,n,(int)((n+size-1)/size));
    }

    @Transactional
    public ItemView create(String email,ItemRequest r){
        if(r==null)throw bad("Missing item");
        Warehouse w=lock(email);
        String sellerSku=sku(r.sku());
        if(sellerSku.isBlank())sellerSku="manual-"+UUID.randomUUID();
        if(sellerItem(w.getId(),sellerSku)!=null)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"SKU already exists in your warehouse");
        return view(create(w,sellerSku,r,category(r.categoryId())));
    }
    @Transactional
    public ItemView update(String email,UUID listingId,UpdateRequest r){
        if(r==null)throw bad("Missing changes");
        Warehouse w=lock(email);
        WarehouseProduct item=inventory.lockListing(listingId);
        if(item==null || !item.getWareHouse().getId().equals(w.getId()))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Listing not found");
        if(!item.isSellerManaged())throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Shared catalog products cannot have names edited by sellers");
        if(item.isAdminBlocked())throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Admin blocked listing");
        Product p=item.getProduct();
        if(r.nameEn()!=null)p.setNameEn(name(r.nameEn()));
        if(r.nameAr()!=null)p.setNameAr(val(r.nameAr(),255,"nameAr"));
        if(r.strength()!=null)p.setStrength(val(r.strength(),255,"strength"));
        if(r.dosageForm()!=null)p.setDosageForm(val(r.dosageForm(),255,"dosageForm"));
        if(r.packaging()!=null)p.setPackageDescription(val(r.packaging(),512,"packaging"));
        if(r.price()!=null)item.setPrice(price(r.price()));
        if(r.quantity()!=null)item.setQuantity(qty(r.quantity()));
        return view(item);
    }

    @Transactional
    public ItemView availability(String email,UUID listingId,boolean active){
        Warehouse w=lock(email);
        WarehouseProduct wp=inventory.lockListing(listingId);
        if(wp==null || !wp.getWareHouse().getId().equals(w.getId()))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Listing not found");
        if(wp.isAdminBlocked())throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Admin blocked listing");
        wp.setActive(active);return view(wp);
    }

    // New easy import: every row with a valid name, price and quantity becomes a seller-owned listing.
    // Old matching-based importer remains unchanged and is still available for legacy workflows.
    private record Parsed(ItemRequest item,int line,String sku) {}
    private record Inspected(List<Parsed> items,int total,int duplicates,List<String> errors,
                             List<PreviewRow> sample) {}
    private static String column(String s){return WarehouseImportMatcher.normalize(s).replace(" ","");}
    private Integer col(List<String> headers,String...aliases) {
        for(int i=0;i<headers.size();i++) {
            String h=column(headers.get(i));
            for(String alias:aliases) if(h.equals(column(alias)))return i;
        }return null;
    }
    private String cell(List<String> cells,Integer column){
        return column==null || column<0 || column>=cells.size()?"":cells.get(column).trim();
    }
    private String hash(String input){
        try {
            byte[] dig=MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
            return "auto-"+HexFormat.of().formatHex(dig,0,16);
        } catch(Exception e){throw new IllegalStateException(e);}
    }
    private Inspected inspect(MultipartFile f) {
        var parsed=parser.parse(f);
        var heads=parsed.headers();
        Integer iname=col(heads,"name_en","nameen","name","drug name","اسم الصنف","اسم الدواء","الصنف","الدواء");
        Integer iprice=col(heads,"price","selling price","wholesale price","السعر","سعر البيع","سعر المبيع");
        Integer iqty=col(heads,"quantity","qty","stock","الكمية","الرصيد","المتوفر");
        if(iname==null || iprice==null || iqty==null)
            throw bad("Columns name, price, quantity are required");
        Integer is=col(heads,"sku","item code","barcode","كود الصنف","باركود");
        Integer iar=col(heads,"name_ar","namear","الاسم العربي");
        Integer istr=col(heads,"strength","العيار","التركيز");
        Integer iform=col(heads,"dosage_form","dosage form","الشكل الصيدلاني");
        Integer ipack=col(heads,"packaging","package","العبوة","التعبئة");
        List<Parsed> ready=new ArrayList<>();List<String> errors=new ArrayList<>();
        List<PreviewRow> sample=new ArrayList<>();Set<String> used=new HashSet<>();int dups=0;
        for(var row:parsed.rows()) {
            String nm=cell(row.cells(),iname),cost=cell(row.cells(),iprice),count=cell(row.cells(),iqty);
            String code=cell(row.cells(),is),strength=cell(row.cells(),istr);
            String form=cell(row.cells(),iform),pack=cell(row.cells(),ipack);
            try {
                name(nm);val(cell(row.cells(),iar),255,"nameAr");
                val(strength,255,"strength");val(form,255,"form");val(pack,512,"packaging");
                BigDecimal p=price(numberParser.price(cost));int q=qty(numberParser.quantity(count));
                if(code.isBlank())code=hash(WarehouseImportMatcher.normalize(nm+"|"+strength+"|"+form+"|"+pack));
                code=sku(code);
                if(!used.add(code)){dups++;throw bad("Repeated SKU in file");}
                ItemRequest item=new ItemRequest(code,nm,cell(row.cells(),iar),strength,
                        form,pack,null,p,q);
                ready.add(new Parsed(item,row.sourceLine(),code));
                if(sample.size()<10)sample.add(new PreviewRow(row.sourceLine(),code,nm,p.toPlainString(),""+q,""));
            }catch(Exception e){
                String msg=e instanceof ResponseStatusException x ? x.getReason() : e.getMessage();
                if(errors.size()<25)errors.add("Line "+row.sourceLine()+": "+msg);
                if(sample.size()<10)sample.add(new PreviewRow(row.sourceLine(),code,nm,cost,count,msg));
            }
        }
        return new Inspected(ready,parsed.rows().size(),dups,errors,sample);
    }
    public ImportPreview preview(String email,MultipartFile f) {
        wh(email);
        var x=inspect(f);
        return new ImportPreview(x.total(),x.items().size(),x.total()-x.items().size(),
                x.duplicates(),x.sample(),x.errors());
    }
    @Transactional
    public ImportResult importFile(String email,MultipartFile f,boolean confirm,UUID categoryId){
        if(!confirm)throw bad("Explicit confirmation required");
        Warehouse w=lock(email);
        var x=inspect(f);
        if(x.total()==0 || x.items().size()!=x.total())
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Fix invalid or repeated rows before import");
        Category cat=category(categoryId);
        var list=em.createQuery("""
                select wp from warehouse_product wp where wp.wareHouse.id=:wid
                  and wp.sellerManaged=true and wp.sellerSku is not null
                """,WarehouseProduct.class).setParameter("wid",w.getId()).getResultList();
        Map<String,WarehouseProduct> existing=new HashMap<>();
        for(var wp:list)existing.put(wp.getSellerSku(),wp);
        int created=0,updated=0;
        for(var entry:x.items()) {
            var r=entry.item();WarehouseProduct wp=existing.get(entry.sku());
            if(wp==null){
                wp=create(w,entry.sku(),r,cat);existing.put(entry.sku(),wp);created++;
            }else{
                if(wp.isAdminBlocked())throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "An item in the file is blocked by administration: "+entry.sku());
                // Import updates only seller-owned products and their own stock.
                Product p=wp.getProduct();p.setNameEn(name(r.nameEn()));
                p.setNameAr(val(r.nameAr(),255,"nameAr"));
                p.setStrength(val(r.strength(),255,"strength"));
                p.setDosageForm(val(r.dosageForm(),255,"dosageForm"));
                p.setPackageDescription(val(r.packaging(),512,"packaging"));
                wp.setPrice(price(r.price()));wp.setQuantity(qty(r.quantity()));
                wp.setActive(true);updated++;
            }
        }
        return new ImportResult(created,updated,x.total(),0);
    }
}
