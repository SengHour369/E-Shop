package com.example.eshop.catalog.controller;

import com.example.eshop.catalog.service.InventoryAdjustmentService;
import com.example.eshop.catalog.dto.response.ResponseErrorTemplate;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.*;

@RestController @RequiredArgsConstructor
@RequestMapping("/api/v1/inventory/adjustments")
public class InventoryAdjustmentController {
    private final InventoryAdjustmentService service;
    @PostMapping(consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseErrorTemplate save(@RequestPart("details") @Valid InventoryAdjustmentService.Details details,
      @RequestPart(value="files",required=false) java.util.List<MultipartFile> files) throws Exception {
        return ResponseErrorTemplate.success("Adjustment saved",service.save(details,files==null?java.util.List.of():files));
    }
    @GetMapping public ResponseErrorTemplate get(@RequestParam String reference) throws Exception {
        return ResponseErrorTemplate.success("Adjustment retrieved",service.get(reference));
    }
    @GetMapping("/attachment") public ResponseEntity<byte[]> attachment(@RequestParam String reference,@RequestParam int index) throws Exception {
        var attachment=service.attachment(reference,index);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM)
          .header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename(attachment.name(),java.nio.charset.StandardCharsets.UTF_8).build().toString())
          .header("X-Content-Type-Options","nosniff").body(java.util.Base64.getDecoder().decode(attachment.data()));
    }
}
