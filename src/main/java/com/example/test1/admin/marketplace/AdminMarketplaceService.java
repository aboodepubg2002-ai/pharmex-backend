package com.example.test1.admin.marketplace;

import com.example.test1.warehousProduct.WarehouseProduct;
import jakarta.persistence.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Service
public class AdminMarketplaceService {
    @PersistenceContext private EntityManager em;

    public record Stats(long allListings,long visibleListings,long inStock,
                        long outOfStock,long blocked,long sellers,long sellerManaged) {}
    public record Listing(UUID listingId,UUID productId,String warehouseName,UUID warehouseId,
                          String governorate,String nameEn,String nameAr,String strength,
                          String dosageForm,String packaging,String sku,BigDecimal price,
                          int quantity,boolean active,boolean adminBlocked,boolean sellerManaged,
                          String blockReason) {}
    public record Page(List<Listing> items,int page,int size,long totalElements,int totalPages) {}
    public record Decision(boolean blocked,String reason) {}

    private String filter(String state){
        String s=state==null?"ALL":state.toUpperCase(Locale.ROOT);
        if(!Set.of("ALL","VISIBLE","AVAILABLE","OUT","ARCHIVED","BLOCKED").contains(s))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid filter");
        return s;
    }
    private String where(String state,UUID warehouseId){
        StringBuilder w=new StringBuilder(" where (lower(p.nameEn) like :q escape '!' "
                +"or lower(p.nameAr) like :q escape '!' or lower(w.warehouseName) like :q escape '!')");
        if(warehouseId!=null)w.append(" and w.id = :warehouseId");
        switch(state){
            case "VISIBLE"->w.append(" and wp.active=true and wp.adminBlocked=false");
            case "AVAILABLE"->w.append(" and wp.active=true and wp.adminBlocked=false and wp.quantity>0");
            case "OUT"->w.append(" and wp.active=true and wp.adminBlocked=false and wp.quantity=0");
            case "ARCHIVED"->w.append(" and wp.active=false and wp.adminBlocked=false");
            case "BLOCKED"->w.append(" and wp.adminBlocked=true");
            default -> { }
        }
        return w.toString();
    }
    private void bind(Query query,String q,UUID wh){
        String x=q==null?"":q.trim().toLowerCase(Locale.ROOT);
        String esc=x.replace("!","!!").replace("%","!%").replace("_","!_");
        query.setParameter("q","%"+esc+"%");
        if(wh!=null)query.setParameter("warehouseId",wh);
    }
    private Listing row(WarehouseProduct wp){
        var p=wp.getProduct();var w=wp.getWareHouse();
        return new Listing(wp.getId(),p.getId(),w.getWarehouseName(),w.getId(),
                w.getGovernorate()==null?"":w.getGovernorate().name(),
                p.getNameEn(),p.getNameAr(),p.getStrength(),p.getDosageForm(),
                p.getPackageDescription(),wp.getSellerSku(),wp.getPrice(),wp.getQuantity(),
                wp.isActive(),wp.isAdminBlocked(),wp.isSellerManaged(),wp.getAdminBlockReason());
    }
    @Transactional(readOnly=true)
    public Page list(String q,String state,UUID warehouseId,int page,int size){
        if(q!=null&&q.length()>120||page<0||size<1||size>50 || (long)page*size>Integer.MAX_VALUE)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid query");
        String s=filter(state),w=where(s,warehouseId);
        var count=em.createQuery("select count(wp) from warehouse_product wp join wp.product p join wp.wareHouse w"+w,Long.class);
        bind(count,q,warehouseId);
        long total=count.getSingleResult();
        var select=em.createQuery("select wp from warehouse_product wp join fetch wp.product p join fetch wp.wareHouse w"+w+
                " order by w.warehouseName asc, p.nameEn asc, wp.id asc",WarehouseProduct.class);
        bind(select,q,warehouseId);
        return new Page(select.setFirstResult(page*size).setMaxResults(size).getResultList().stream()
                .map(this::row).toList(),page,size,total,(int)((total+size-1)/size));
    }
    private long count(String where){return em.createQuery("select count(wp) from warehouse_product wp "+where,Long.class).getSingleResult();}
    @Transactional(readOnly=true)
    public Stats stats(){
        long total=count(""),visible=count("where wp.active=true and wp.adminBlocked=false");
        long inStock=count("where wp.active=true and wp.adminBlocked=false and wp.quantity>0");
        long outStock=count("where wp.active=true and wp.adminBlocked=false and wp.quantity=0");
        long blocked=count("where wp.adminBlocked=true"), managed=count("where wp.sellerManaged=true");
        long sellers=em.createQuery("select count(distinct wp.wareHouse.id) from warehouse_product wp",Long.class).getSingleResult();
        return new Stats(total,visible,inStock,outStock,blocked,sellers,managed);
    }
    @Transactional
    public Listing decide(UUID id,String actor,Decision d){
        if(d==null||d.reason()==null||d.reason().trim().length()<10||d.reason().trim().length()>500)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Reason required (10-500 characters)");
        if(actor==null||actor.isBlank())throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        WarehouseProduct wp=em.find(WarehouseProduct.class,id,LockModeType.PESSIMISTIC_WRITE);
        if(wp==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Listing not found");
        if(wp.isAdminBlocked()==d.blocked())
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Status unchanged");
        wp.setAdminBlocked(d.blocked());
        wp.setAdminBlockReason(d.blocked()?d.reason().trim():null);
        wp.setAdminBlockedBy(d.blocked()?actor:null);
        wp.setAdminBlockedAt(d.blocked()?Instant.now():null);
        if(d.blocked())wp.setActive(false);
        MarketplaceModerationEvent event=new MarketplaceModerationEvent();
        event.setListingId(id);event.setAdminEmail(actor);
        event.setActionType(d.blocked()?"BLOCK":"UNBLOCK");event.setReason(d.reason().trim());
        em.persist(event);
        return row(wp);
    }
}
