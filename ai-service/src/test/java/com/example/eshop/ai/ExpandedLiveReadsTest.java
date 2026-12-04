package com.example.eshop.ai;

import com.example.eshop.ai.client.*;
import com.example.eshop.ai.enums.*;
import com.example.eshop.ai.registry.*;
import com.example.eshop.ai.service.*;
import com.example.eshop.common.security.*;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ExpandedLiveReadsTest {
    final ObjectMapper mapper = new ObjectMapper();
    final LivePermissionService permissions = mock(LivePermissionService.class);
    final AiToolRegistry registry = new AiToolRegistry(permissions);
    final CatalogToolClient catalog = mock(CatalogToolClient.class);
    final OrderToolClient orders = mock(OrderToolClient.class);
    final AiToolExecutor executor = new AiToolExecutor(catalog,orders,null,null,registry,null,null,null,null,null,null,mapper,null);
    @BeforeEach void authenticate() {
        var actor = new UsernamePasswordAuthenticationToken("customer","",List.of()); actor.setDetails(Map.of("userId",43L));
        SecurityContextHolder.getContext().setAuthentication(actor);
        when(permissions.current()).thenReturn(new PermissionSnapshot(43,false,Set.of()));
    }
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }
    @Test void customerCanBrowseButCannotAccessAdminData() throws Exception {
        when(catalog.browse("Bearer customer",null,2,20)).thenReturn(mapper.readTree("{\"items\":[{\"id\":11,\"name\":\"Actual name\"}],\"page\":2,\"totalElements\":30}"));
        var result = executor.execute(registry.find(AiIntent.PRODUCT_LIST),mapper.readTree("{\"page\":2}"),"Bearer customer");
        assertThat(result.path("items").get(0).path("name").asText()).isEqualTo("Actual name");
        assertThatThrownBy(() -> registry.authorize(AiIntent.ADMIN_TOOL_LIST)).isInstanceOf(AiFailure.class);
    }
    @Test void batchExecutesIndependentAuthorizedReadsAndPreservesNames() throws Exception {
        when(catalog.browse("Bearer customer",null,1,20)).thenReturn(mapper.readTree("{\"items\":[{\"name\":\"Live product\"}]}"));
        when(orders.mine("Bearer customer")).thenReturn(mapper.readTree("[{\"orderNumber\":\"OWNED-1\"}]"));
        var params=mapper.createObjectNode().put("requestsJson","[{\"tool\":\"PRODUCT_LIST\",\"parameters\":{}},{\"tool\":\"MY_ORDERS\",\"parameters\":{}}]");
        var result=executor.execute(registry.find(AiIntent.READ_BATCH),params,"Bearer customer");
        assertThat(result.toString()).contains("Live product","OWNED-1");
        verify(catalog).browse("Bearer customer",null,1,20); verify(orders).mine("Bearer customer");
    }
    @Test void batchValidatesAllGrantsBeforeDispatchAndCannotRunWritesOrRecurse() {
        for (String forbidden : List.of("ADMIN_TOOL_LIST","CART_ADD","READ_BATCH")) {
            var params=mapper.createObjectNode().put("requestsJson","[{\"tool\":\"PRODUCT_LIST\",\"parameters\":{}},{\"tool\":\""+forbidden+"\",\"parameters\":{}}]");
            assertThatThrownBy(() -> executor.execute(registry.find(AiIntent.READ_BATCH),params,"Bearer customer")).isInstanceOf(AiFailure.class);
        }
        verifyNoInteractions(catalog,orders);
    }
}
