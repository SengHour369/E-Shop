package com.example.eshop.catalog.service;

import com.example.eshop.catalog.dto.request.InventoryRequest;
import com.example.eshop.catalog.model.InventoryAdjustment;
import com.example.eshop.catalog.repository.*;
import com.example.eshop.common.exception.BusinessLogicException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.multipart.MultipartFile;
import java.util.*;

@Service @RequiredArgsConstructor
public class InventoryAdjustmentService {
    private final InventoryAdjustmentRepository documents;
    private final InventoryRepository inventory;
    private final InventoryService stock;
    private final ObjectMapper json;
    public record Line(@NotNull Long id,@NotNull @PositiveOrZero Long before,@NotNull Long quantity) {}
    public record Details(@NotBlank @Size(max=120) String reference,@NotBlank String date,
      @NotBlank String type,@NotBlank @Size(max=500) String reason,@Size(max=500) String notes,
      @Size(max=200) String relatedReference,@Size(max=200) String warehouse,
      @NotEmpty @Size(max=100) List<@Valid Line> lines) {}
    public record Attachment(String name,String type,String data) {}
    public record Result(Long id,long quantity) {}
    public record Document(Details details,List<Attachment> attachments,List<Result> results) {}
    private String actor(){return SecurityContextHolder.getContext().getAuthentication().getName();}
    @Transactional(rollbackFor=Exception.class)
    public Map<String,Object> save(Details details,List<MultipartFile> files) throws Exception {
        if(!Set.of("correction","damage","loss","found","count").contains(details.type()))throw new BusinessLogicException("Choose a valid adjustment type");
        try{java.time.LocalDateTime.parse(details.date());}catch(Exception e){throw new BusinessLogicException("Enter a valid adjustment date");}
        if(files.size()>4)throw new BusinessLogicException("Attach at most four files");
        List<Attachment> attachments=new ArrayList<>();
        for(var file:files){
            String name=Objects.toString(file.getOriginalFilename(),"attachment").replaceAll("[\\r\\n\\\\/]","_");
            if(file.isEmpty()||file.getSize()>5*1024*1024||!name.toLowerCase(Locale.ROOT).matches(".*\\.(png|jpg|jpeg|webp|pdf|xls|xlsx|csv)$"))throw new BusinessLogicException("Use image, PDF, Excel or CSV attachments up to 5 MB each");
            attachments.add(new Attachment(name,Objects.toString(file.getContentType(),"application/octet-stream"),Base64.getEncoder().encodeToString(file.getBytes())));
        }
        String fingerprint=java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(json.writeValueAsBytes(List.of(details,attachments))));
        var existing=documents.findById(details.reference());
        if(existing.isPresent()){
            if(!existing.get().getActor().equals(actor())||!existing.get().getFingerprint().equals(fingerprint))throw new BusinessLogicException("This reference has already been used. Generate a new reference.");
            return view(json.readValue(existing.get().getDocument(),Document.class));
        }
        if(details.lines().stream().map(Line::id).distinct().count()!=details.lines().size())throw new BusinessLogicException("A product can only appear once");
        // Lock in ID order so concurrent adjustments cannot silently overwrite each other.
        List<Result> results=new ArrayList<>();
        for(var line:details.lines().stream().sorted(Comparator.comparing(Line::id)).toList()){
            var current=inventory.findLockedById(line.id()).orElseThrow(()->new BusinessLogicException("Inventory no longer exists"));
            if(!Objects.equals(current.getQuantity(),line.before()))throw new BusinessLogicException("Stock changed. Refresh stock and try again.");
            if(details.warehouse()!=null&&!details.warehouse().isBlank()&&!details.warehouse().equals(current.getWarehouseLocation()))throw new BusinessLogicException("A selected product belongs to another warehouse");
            if(line.quantity()==0)throw new BusinessLogicException("Enter a non-zero adjustment quantity");
            if(Set.of("damage","loss").contains(details.type())&&line.quantity()>0)throw new BusinessLogicException("Damage and loss must decrease stock");
            if(details.type().equals("found")&&line.quantity()<0)throw new BusinessLogicException("Found stock must increase stock");
            long after;
            try{after=Math.addExact(current.getQuantity(),line.quantity());}catch(ArithmeticException e){throw new BusinessLogicException("Quantity is too large");}
            if(after<0||after<current.getReservedQuantity())throw new BusinessLogicException("Stock cannot fall below zero or reserved stock");
            stock.adjustQuantity(line.id(),InventoryRequest.builder().quantity(after).warehouseLocation(current.getWarehouseLocation()).lowStockThreshold(current.getLowStockThreshold()).adjustmentReference(details.reference()).adjustmentReason(details.reason()).build());
            results.add(new Result(line.id(),after));
        }
        var document=new Document(details,attachments,results);
        var entity=new InventoryAdjustment();entity.setReference(details.reference());entity.setActor(actor());entity.setFingerprint(fingerprint);entity.setCreatedAt(java.time.Instant.now());entity.setDocument(json.writeValueAsString(document));documents.saveAndFlush(entity);
        return view(document);
    }
    @Transactional(readOnly=true)
    public Map<String,Object> get(String reference) throws Exception{return view(read(reference));}
    private Document read(String reference) throws Exception {
        var entity=documents.findById(reference).orElseThrow(()->new BusinessLogicException("Adjustment not found"));
        return json.readValue(entity.getDocument(),Document.class);
    }
    private Map<String,Object> view(Document document){return Map.of("details",document.details(),"results",document.results(),"attachments",document.attachments().stream().map(a->Map.of("name",a.name(),"type",a.type())).toList());}
    @Transactional(readOnly=true)
    public Attachment attachment(String reference,int index) throws Exception {
        var files=read(reference).attachments();if(index<0||index>=files.size())throw new BusinessLogicException("Attachment not found");return files.get(index);
    }
}
