package com.example.eshop.catalog.service;
import com.example.eshop.catalog.model.*;
import com.example.eshop.catalog.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.mock.web.MockMultipartFile;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
class InventoryAdjustmentServiceTest {
    InventoryAdjustmentRepository docs=mock(InventoryAdjustmentRepository.class);
    InventoryRepository inventory=mock(InventoryRepository.class);
    InventoryService stock=mock(InventoryService.class);
    InventoryAdjustmentService service=new InventoryAdjustmentService(docs,inventory,stock,new ObjectMapper());
    InventoryAdjustmentService.Details details(String type,long before,long delta){return new InventoryAdjustmentService.Details("ADJ-TEST","2026-10-25T19:20",type,"Count correction","Notes","ORDER-1","Main",List.of(new InventoryAdjustmentService.Line(1L,before,delta)));}
    @BeforeEach void setup(){SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("admin","unused",List.of()));when(docs.findById(anyString())).thenReturn(Optional.empty());when(inventory.findLockedById(1L)).thenReturn(Optional.of(Inventory.builder().id(1L).quantity(10L).reservedQuantity(2L).warehouseLocation("Main").lowStockThreshold(5).build()));}
    @AfterEach void clear(){SecurityContextHolder.clearContext();}
    @Test void persistsMetadataAttachmentsAndDoesNotRepeatAnIdenticalRequest() throws Exception {
        when(docs.saveAndFlush(any())).thenAnswer(call->{InventoryAdjustment entity=call.getArgument(0);when(docs.findById(entity.getReference())).thenReturn(Optional.of(entity));return entity;});
        var files=List.<org.springframework.web.multipart.MultipartFile>of(new MockMultipartFile("files","evidence.csv","text/csv","count,10".getBytes()));
        var result=service.save(details("correction",10,2),files);assertEquals(1,((List<?>)result.get("attachments")).size());service.save(details("correction",10,2),files);verify(stock,times(1)).adjustQuantity(eq(1L),any());
        assertEquals("evidence.csv",service.attachment("ADJ-TEST",0).name());
    }
    @Test void rejectsStaleStockReservedStockWrongSignsAndUnsupportedFiles() {
        assertThrows(Exception.class,()->service.save(details("correction",9,1),List.of()));
        assertThrows(Exception.class,()->service.save(details("correction",10,-9),List.of()));
        assertThrows(Exception.class,()->service.save(details("damage",10,1),List.of()));
        assertThrows(Exception.class,()->service.save(details("correction",10,1),List.of(new MockMultipartFile("files","bad.exe","application/octet-stream",new byte[]{1}))));
        verifyNoInteractions(stock);verify(docs,never()).saveAndFlush(any());
    }
}
