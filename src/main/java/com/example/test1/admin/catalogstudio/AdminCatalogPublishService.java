package com.example.test1.admin.catalogstudio;

import com.example.test1.admin.access.AdminAccessService;
import com.example.test1.admin.catalog.AdminCatalogCategoryRepository;
import com.example.test1.admin.catalog.AdminCatalogProductRepository;
import com.example.test1.admin.catalog.OfficialCatalogRecordRepository;
import com.example.test1.admin.catalog.OfficialCatalogRecord;
import com.example.test1.categories.Category;
import com.example.test1.product.Product;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.*;

/**
 * Connects editorial catalog to the real Product table read by /api/warehouse/inventory/catalog.
 * Never creates WarehouseProduct, changes listing prices/quantities, or modifies old order snapshots.
 */
@Service
public class AdminCatalogPublishService {
    private static final int BATCH_SIZE = 150;
    private final JdbcTemplate jdbc;
    private final AdminAccessService access;
    private final AdminCatalogProductRepository products;
    private final AdminCatalogCategoryRepository categories;
    private final CatalogProductLinkRepository links;
    private final OfficialCatalogRecordRepository officialRecords;

    public record PublishBatchResult(int processed, long remaining, long published, long skippedNoEnglish) {}

    public AdminCatalogPublishService(JdbcTemplate jdbc, AdminAccessService access,
            AdminCatalogProductRepository products, AdminCatalogCategoryRepository categories,
            CatalogProductLinkRepository links, OfficialCatalogRecordRepository officialRecords) {
        this.jdbc=jdbc; this.access=access; this.products=products;
        this.categories=categories; this.links=links; this.officialRecords=officialRecords;
    }

    private String str(Map<String,Object> row,String key){
        Object value=row.get(key); return value==null?"":value.toString().trim();
    }
    private String orEnglish(String arabic,String english) {
        // Deliberately expose the Latin name in both legacy name fields when Arabic is absent.
        // Existing mobile views and inventory imports assume nameAr is never null.
        return arabic.isBlank()?english:arabic;
    }
    private Category defaultCategory(){
        return categories.findByNameEn("Uncategorized Medicines")
                .orElseGet(() -> categories.saveAndFlush(Category.builder()
                        .nameAr("أدوية غير مصنفة")
                        .nameEn("Uncategorized Medicines")
                        .imageUrl("catalogue-unclassified-placeholder")
                        .date(Instant.now()).build()));
    }
    private Map<String,Object> getRow(String id) {
        var found=jdbc.queryForList("select id,source_key,name_ar,name_en,active_ingredient,strength,dosage_form,packaging,manufacturer,review_status from dawakom_catalog_entries where id=?",id);
        if(found.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Catalog entry missing");
        return found.get(0);
    }
    private void upsertProduct(Map<String,Object> row,Category defaultCategory){
        String id=str(row,"id"), en=str(row,"name_en"), status=str(row,"review_status");
        if("PUBLISHED".equals(status) && en.isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"English name is required");
        var existing=links.findById(id);
        if(existing.isEmpty() && !"PUBLISHED".equals(status))return;
        Product fromOldCatalog=null;
        if(existing.isEmpty()) {
            String sourceKey=str(row,"source_key");
            if(sourceKey.matches("SY-MOH-[0-9]{1,16}")) {
                fromOldCatalog=officialRecords.findById(sourceKey.substring(7))
                        .map(OfficialCatalogRecord::getProduct).orElse(null);
            }
        }
        final boolean reusedOld=fromOldCatalog!=null;
        Product p=existing.map(CatalogProductLink::getProduct)
                .orElse(reusedOld?fromOldCatalog:new Product());
        if(!"PUBLISHED".equals(status)) {
            // Unpublish safely: retain Product and historical inventory/order references.
            p.setActive(false); products.save(p);return;
        }
        p.setNameEn(en);
        p.setNameAr(orEnglish(str(row,"name_ar"),en));
        if(existing.isEmpty() && !reusedOld) {
            p.setCategory(defaultCategory);
            // Compatible with databases still requiring non-null legacy description/image fields.
            String summary=str(row,"active_ingredient");
            if(summary.isBlank()) summary=en;
            if(summary.length()>255) summary=summary.substring(0,255);
            p.setDescriptionAr(summary);
            p.setDescriptionEn(summary);
            p.setImageUrl("catalogue-unclassified-placeholder");
        }
        p.setComposition(str(row,"active_ingredient"));
        p.setStrength(str(row,"strength"));
        p.setDosageForm(str(row,"dosage_form"));
        p.setPackageDescription(str(row,"packaging"));
        p.setActive(true);
        // Existing Product ID is retained on edits; prices and stock belong to WarehouseProduct.
        p=products.save(p);
        if(existing.isEmpty())links.save(new CatalogProductLink(id,p));
    }

    /** Invoked by AdminCatalogStudioService.save() inside the same DB transaction. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void syncEditedEntry(String id) {
        var row=getRow(id);
        if("PUBLISHED".equals(str(row,"review_status")))
            upsertProduct(row,defaultCategory());
        else upsertProduct(row,null);
    }

    /** At most BATCH_SIZE changes per transaction to avoid long locks and timeouts. */
    @Transactional
    public PublishBatchResult publishNextBatch(Authentication actor) {
        access.require(actor,"CATALOG_EDIT");
        var ids=jdbc.queryForList("""
            select e.id from dawakom_catalog_entries e
            where trim(e.name_en) <> '' and
              (e.review_status='REVIEW' or (e.review_status='PUBLISHED' and
              not exists(select 1 from dawakom_catalog_product_link l where l.entry_id=e.id)))
            order by e.id limit ? for update
            """,String.class,BATCH_SIZE);
        if(!ids.isEmpty()) {
            Category cat=defaultCategory();
            for(String id:ids) {
                jdbc.update("update dawakom_catalog_entries set review_status='PUBLISHED' where id=?",id);
                upsertProduct(getRow(id),cat);
            }
            products.flush();
            links.flush();
            jdbc.update("insert into dawakom_catalog_audit(actor_email,action_name,item_id,description) values(?, 'PUBLISH', null, ?)",
                    actor.getName(),"Published "+ids.size()+" records to Product catalog");
        }
        Long pending=jdbc.queryForObject("""
            select count(*) from dawakom_catalog_entries e
            where trim(e.name_en) <> '' and
              (e.review_status='REVIEW' or (e.review_status='PUBLISHED' and
              not exists(select 1 from dawakom_catalog_product_link l where l.entry_id=e.id)))
            """,Long.class);
        Long published=jdbc.queryForObject("select count(*) from dawakom_catalog_product_link",Long.class);
        Long skipped=jdbc.queryForObject("select count(*) from dawakom_catalog_entries where review_status='REVIEW' and trim(name_en)=''",Long.class);
        return new PublishBatchResult(ids.size(),pending==null?0:pending,
                published==null?0:published,skipped==null?0:skipped);
    }
}
